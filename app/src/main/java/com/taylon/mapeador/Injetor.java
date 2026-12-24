package com.taylon.mapeador;

import android.os.SystemClock;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Roda dentro do Shizuku e cria os "dedos" na tela. */
public class Injetor extends IInjetor.Stub {
    private final LinkedHashMap<Integer, float[]> dedos = new LinkedHashMap<>();
    private long inicio;
    private Object gerente;
    private Method injetar;

    public Injetor() {
        for (String classe : new String[]{
                "android.hardware.input.InputManagerGlobal",
                "android.hardware.input.InputManager"}) {
            try {
                Class<?> c = Class.forName(classe);
                gerente = c.getMethod("getInstance").invoke(null);
                injetar = c.getMethod("injectInputEvent", InputEvent.class, int.class);
                break;
            } catch (Exception e) {
                android.util.Log.w("Mapeador", "sem " + classe, e);
            }
        }
    }

    // config: largura, altura, camX, camY, tiroX, tiroY, miraX, miraY,
    //         item1X, item1Y, item2X, item2Y, item3X, item3Y, sensH, sensV,
    //         tiroH%, tiroV%, Hz, suavizar%, arrastarTiro
    private static final int DEDO_ITEM = 27, DEDO_CAMERA = 28, DEDO_TIRO = 29, DEDO_MIRA = 30;
    private static boolean carregado = false;
    private volatile boolean mouseLigado = false;
    private Thread leitor;

    private static native int pegarMouse();
    private static native int lerMouse(int fd, int[] saida, int espera);
    private static native void largarMouse(int fd);

    @Override
    public boolean ligarMouse(String biblioteca, float[] config) {
        desligarMouse();
        int fd;
        try {
            if (!carregado) {
                System.load(biblioteca);
                carregado = true;
            }
            fd = pegarMouse();
        } catch (Throwable e) {
            android.util.Log.e("Mapeador", "falha no mouse", e);
            return false;
        }
        if (fd < 0) return false;
        mouseLigado = true;
        leitor = new Thread(() -> lerSempre(fd, config));
        leitor.start();
        return true;
    }

    @Override
    public void desligarMouse() {
        mouseLigado = false;
        if (leitor != null) {
            try {
                leitor.join(1000);
            } catch (InterruptedException ignored) {
            }
            leitor = null;
        }
    }

    private void lerSempre(int fd, float[] c) {
        int[] ev = new int[3];
        int dx = 0, dy = 0;
        boolean atirando = false;
        float camX = c[2], camY = c[3], tiroX = c[4], tiroY = c[5];
        long ultimo = 0;
        long enviado = 0;
        // Junta os movimentos e manda no máximo um a cada 8 ms, para não entupir o jogo
        final int intervalo = Math.max(4, Math.round(1000f / c[18]));
        final float suavizar = c[19] / 100f;
        float restoX = 0, restoY = 0;
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);
        try {
            while (mouseLigado) {
                boolean pendente = dx != 0 || dy != 0
                        || Math.abs(restoX) >= 0.5f || Math.abs(restoY) >= 0.5f;
                int r = lerMouse(fd, ev, pendente ? 2 : 100);
                if (r < 0) break;
                long agora = SystemClock.uptimeMillis();
                // Mouse parado por um tempo: levanta o dedo da câmera
                if (r == 0 && !pendente && agora - ultimo > 600) soltar(DEDO_CAMERA);
                if (r == 0 && (!pendente || agora - enviado < intervalo)) continue;
                if (r == 0) {
                    ev[0] = 0;
                    ev[1] = 0;
                }
                int tipo = ev[0], codigo = ev[1], valor = ev[2];
                if (tipo == 2 && codigo == 0) {
                    dx += valor;
                } else if (tipo == 2 && codigo == 1) {
                    dy += valor;
                } else if (tipo == 2 && codigo == 8 && valor < 0) {
                    for (int i = 8; i <= 12; i += 2) {
                        baixar(DEDO_ITEM, c[i], c[i + 1]);
                        SystemClock.sleep(25);
                        soltar(DEDO_ITEM);
                        SystemClock.sleep(15);
                    }
                } else if (tipo == 1 && codigo == 0x110) {
                    atirando = valor != 0;
                    if (atirando) {
                        if (c[20] == 1) soltar(DEDO_CAMERA);
                        tiroX = c[4];
                        tiroY = c[5];
                        baixar(DEDO_TIRO, tiroX, tiroY);
                    } else {
                        soltar(DEDO_TIRO);
                    }
                } else if (tipo == 1 && codigo == 0x111) {
                    if (valor != 0) baixar(DEDO_MIRA, c[6], c[7]);
                    else soltar(DEDO_MIRA);
                } else if (tipo == 0 && (pendente || dx != 0 || dy != 0) && agora - enviado >= intervalo) {
                    enviado = agora;
                    float totalX = restoX + dx * c[14] / 100f * (atirando ? c[16] / 100f : 1);
                    float totalY = restoY + dy * c[15] / 100f * (atirando ? c[17] / 100f : 1);
                    float mx = totalX * (1 - suavizar), my = totalY * (1 - suavizar);
                    restoX = totalX - mx;
                    restoY = totalY - my;
                    dx = 0;
                    dy = 0;
                    ultimo = SystemClock.uptimeMillis();
                    if (atirando && c[20] == 1) {
                        // Modo antigo: o próprio dedo do tiro arrasta a mira (puxada)
                        tiroX = Math.max(1, Math.min(c[0] - 1, tiroX + mx));
                        tiroY = Math.max(1, Math.min(c[1] - 1, tiroY + my));
                        mover(DEDO_TIRO, tiroX, tiroY);
                    } else {
                        boolean saiu = camX + mx < c[0] * 0.45f || camX + mx > c[0] * 0.95f
                                || camY + my < c[1] * 0.1f || camY + my > c[1] * 0.9f;
                        if (saiu) soltar(DEDO_CAMERA);
                        if (saiu || !temDedo(DEDO_CAMERA)) {
                            camX = c[2];
                            camY = c[3];
                            baixar(DEDO_CAMERA, camX, camY);
                        }
                        camX += mx;
                        camY += my;
                        mover(DEDO_CAMERA, camX, camY);
                    }
                }
            }
        } finally {
            soltar(DEDO_CAMERA);
            soltar(DEDO_TIRO);
            soltar(DEDO_MIRA);
            largarMouse(fd);
        }
    }

    private synchronized boolean temDedo(int id) {
        return dedos.containsKey(id);
    }

    @Override
    public void resolucao(int largura, int altura, int densidade) {
        if (largura <= 0) {
            comando("wm", "size", "reset");
            comando("wm", "density", "reset");
        } else {
            comando("wm", "size", largura + "x" + altura);
            comando("wm", "density", String.valueOf(densidade));
        }
    }

    private void comando(String... partes) {
        try {
            Runtime.getRuntime().exec(partes).waitFor();
        } catch (Exception e) {
            android.util.Log.e("Mapeador", "falha no comando", e);
        }
    }

    @Override
    public void destroy() {
        desligarMouse();
        System.exit(0);
    }

    @Override
    public synchronized void baixar(int id, float x, float y) {
        if (dedos.containsKey(id)) return;
        if (dedos.isEmpty()) inicio = SystemClock.uptimeMillis();
        dedos.put(id, new float[]{x, y});
        int indice = indiceDe(id);
        enviar(dedos.size() == 1 ? MotionEvent.ACTION_DOWN
                : MotionEvent.ACTION_POINTER_DOWN | (indice << MotionEvent.ACTION_POINTER_INDEX_SHIFT));
    }

    @Override
    public synchronized void mover(int id, float x, float y) {
        if (!dedos.containsKey(id)) return;
        dedos.put(id, new float[]{x, y});
        enviar(MotionEvent.ACTION_MOVE);
    }

    @Override
    public synchronized void soltar(int id) {
        if (!dedos.containsKey(id)) return;
        int indice = indiceDe(id);
        enviar(dedos.size() == 1 ? MotionEvent.ACTION_UP
                : MotionEvent.ACTION_POINTER_UP | (indice << MotionEvent.ACTION_POINTER_INDEX_SHIFT));
        dedos.remove(id);
    }

    @Override
    public synchronized void soltarTudo() {
        for (Integer id : new ArrayList<>(dedos.keySet())) soltar(id);
    }

    private int indiceDe(int id) {
        return new ArrayList<>(dedos.keySet()).indexOf(id);
    }

    private void enviar(int acao) {
        int total = dedos.size();
        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[total];
        MotionEvent.PointerCoords[] pontos = new MotionEvent.PointerCoords[total];
        int i = 0;
        for (Integer id : dedos.keySet()) {
            props[i] = new MotionEvent.PointerProperties();
            props[i].id = id;
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            pontos[i] = new MotionEvent.PointerCoords();
            pontos[i].x = dedos.get(id)[0];
            pontos[i].y = dedos.get(id)[1];
            pontos[i].pressure = 1f;
            pontos[i].size = 1f;
            i++;
        }
        MotionEvent evento = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), acao, total,
                props, pontos, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            injetar.invoke(gerente, evento, 0);
        } catch (Exception e) {
            android.util.Log.e("Mapeador", "falha ao injetar", e);
        } finally {
            evento.recycle();
        }
    }
}
