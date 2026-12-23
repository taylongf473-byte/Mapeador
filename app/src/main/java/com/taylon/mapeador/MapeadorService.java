package com.taylon.mapeador;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.RemoteException;
import android.widget.Toast;

import java.util.HashSet;

import rikka.shizuku.Shizuku;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;

public class MapeadorService extends AccessibilityService {
    // nome, código da tecla, posição do centro na tela deitada (fração de 2400x1080)
    private static final Object[][] TECLAS = {
        {"WASD", 0, 574, 150},
        // Botões do mouse (códigos negativos, não são teclas)
        {"CAM", -1, 1560, 430},
        {"Tiro", -2, 2001, 877},
        {"Mira", -3, 2272, 442},
        {"Item1", -4, 2047, 300},
        {"Item2", -5, 2161, 300},
        {"Item3", -6, 2304, 297},
        {"TAB", KeyEvent.KEYCODE_TAB, 61, 250},
        {"E", KeyEvent.KEYCODE_E, 246, 314},
        {"X", KeyEvent.KEYCODE_X, 69, 429},
        {"Caps", KeyEvent.KEYCODE_CAPS_LOCK, 2191, 77},
        {"2", KeyEvent.KEYCODE_2, 2101, 185},
        {"1", KeyEvent.KEYCODE_1, 2198, 187},
        {"Q", KeyEvent.KEYCODE_Q, 2300, 177},
        {"Shift", KeyEvent.KEYCODE_SHIFT_LEFT, 2329, 521},
        {"Espaço", KeyEvent.KEYCODE_SPACE, 2332, 603},
        {"Ctrl", KeyEvent.KEYCODE_CTRL_LEFT, 2339, 677},
        {"Z", KeyEvent.KEYCODE_Z, 2339, 765},
        {"R", KeyEvent.KEYCODE_R, 2349, 845},
        {"G", KeyEvent.KEYCODE_G, 2298, 919},
        {"F5", KeyEvent.KEYCODE_F5, 1361, 881},
        {"5", KeyEvent.KEYCODE_5, 861, 1020},
        {"3", KeyEvent.KEYCODE_3, 1467, 1012},
    };
    private static final int TAMANHO = 100;

    private WindowManager janelas;
    private final SparseArray<TextView> botoes = new SparseArray<>();
    private TextView modo;
    private boolean jogando = false;
    private int largura, altura;
    private static final int ID_JOYSTICK = 0;
    private static final int RAIO = 120;
    private IInjetor injetor;
    private final HashSet<Integer> apertadas = new HashSet<>();
    private boolean joystickAtivo = false;
    private boolean mousePreso = false;

    private void alternarMouse() throws RemoteException {
        if (mousePreso) {
            injetor.desligarMouse();
            mousePreso = false;
        } else {
            SharedPreferences salvo = getSharedPreferences("mapa", MODE_PRIVATE);
            float[] config = new float[16];
            config[0] = largura;
            config[1] = altura;
            // CAM, Tiro, Mira, Item1, Item2 e Item3, nesta ordem
            for (int i = 0; i < 6; i++) {
                float[] c = centro(botoes.get(-1 - i));
                config[2 + i * 2] = c[0];
                config[3 + i * 2] = c[1];
            }
            config[14] = salvo.getInt("sensH", 95);
            config[15] = salvo.getInt("sensV", 145);
            mousePreso = injetor.ligarMouse(
                    getApplicationInfo().nativeLibraryDir + "/libmouse.so", config);
            if (!mousePreso) {
                Toast.makeText(this, "Não consegui pegar o mouse.", Toast.LENGTH_LONG).show();
            }
        }
        modo.setText(mousePreso ? "MOUSE" : "JOGAR");
    }

    private final ServiceConnection conexao = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName nome, IBinder binder) {
            injetor = IInjetor.Stub.asInterface(binder);
        }

        @Override
        public void onServiceDisconnected(ComponentName nome) {
            injetor = null;
        }
    };

    private void conectarShizuku() {
        if (!Shizuku.pingBinder()
                || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        Shizuku.bindUserService(new Shizuku.UserServiceArgs(
                new ComponentName(getPackageName(), Injetor.class.getName()))
                .daemon(false)
                .processNameSuffix("injetor")
                .version(4), conexao);
    }

    @Override
    protected void onServiceConnected() {
        janelas = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics tela = new DisplayMetrics();
        janelas.getDefaultDisplay().getRealMetrics(tela);
        largura = Math.max(tela.widthPixels, tela.heightPixels);
        altura = Math.min(tela.widthPixels, tela.heightPixels);

        conectarShizuku();

        for (Object[] t : TECLAS) {
            criarTecla((String) t[0], (Integer) t[1],
                    (Integer) t[2] / 2400f, (Integer) t[3] / 1080f);
        }

        modo = criarBotao("MOVER", GradientDrawable.RECTANGLE);
        modo.setOnClickListener(v -> alternarModo());
        janelas.addView(modo, criarPosicao(180, 80, largura * 2 / 5, 0));
    }

    private void criarTecla(String nome, int codigo, float fx, float fy) {
        SharedPreferences salvo = getSharedPreferences("mapa", MODE_PRIVATE);
        TextView botao = criarBotao(nome, GradientDrawable.OVAL);
        WindowManager.LayoutParams pos = criarPosicao(TAMANHO, TAMANHO,
                (int) (salvo.getFloat("x" + codigo, fx) * largura) - TAMANHO / 2,
                (int) (salvo.getFloat("y" + codigo, fy) * altura) - TAMANHO / 2);
        botao.setOnTouchListener(new View.OnTouchListener() {
            private float inicioX, inicioY;
            private int origemX, origemY;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    inicioX = e.getRawX();
                    inicioY = e.getRawY();
                    origemX = pos.x;
                    origemY = pos.y;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    pos.x = origemX + (int) (e.getRawX() - inicioX);
                    pos.y = origemY + (int) (e.getRawY() - inicioY);
                    janelas.updateViewLayout(botao, pos);
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    getSharedPreferences("mapa", MODE_PRIVATE).edit()
                            .putFloat("x" + codigo, (pos.x + TAMANHO / 2f) / largura)
                            .putFloat("y" + codigo, (pos.y + TAMANHO / 2f) / altura)
                            .apply();
                }
                return true;
            }
        });
        janelas.addView(botao, pos);
        botoes.put(codigo, botao);
    }

    private void alternarModo() {
        if (!jogando && injetor == null) {
            conectarShizuku();
            Toast.makeText(this, "Conectando ao Shizuku. Confira se ele está em execução "
                    + "e permitido no app, e toque de novo.", Toast.LENGTH_LONG).show();
            return;
        }
        jogando = !jogando;
        if (!jogando) soltarTudo();
        modo.setText(jogando ? "JOGAR" : "MOVER");
        for (int i = 0; i < botoes.size(); i++) {
            TextView botao = botoes.valueAt(i);
            WindowManager.LayoutParams pos = (WindowManager.LayoutParams) botao.getLayoutParams();
            // No modo JOGAR o toque precisa atravessar o botão e chegar no jogo
            if (jogando) {
                pos.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            } else {
                pos.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            }
            pos.alpha = jogando ? 0.3f : 1f;
            janelas.updateViewLayout(botao, pos);
        }
    }

    private TextView criarBotao(String nome, int formato) {
        TextView botao = new TextView(this);
        botao.setText(nome);
        botao.setTextColor(Color.WHITE);
        botao.setTextSize(11);
        botao.setGravity(Gravity.CENTER);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setShape(formato);
        fundo.setColor(0xAA222222);
        fundo.setStroke(4, Color.WHITE);
        botao.setBackground(fundo);
        return botao;
    }

    private WindowManager.LayoutParams criarPosicao(int largura, int altura, int x, int y) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                largura, altura,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = x;
        p.y = y;
        // Conta a área da câmera, para a posição bater com a tela inteira
        if (Build.VERSION.SDK_INT >= 30) {
            p.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        return p;
    }

    @Override
    protected boolean onKeyEvent(KeyEvent evento) {
        int codigo = evento.getKeyCode();
        boolean direcao = codigo == KeyEvent.KEYCODE_W || codigo == KeyEvent.KEYCODE_A
                || codigo == KeyEvent.KEYCODE_S || codigo == KeyEvent.KEYCODE_D;
        TextView tecla = botoes.get(codigo);
        if (jogando && injetor != null && codigo == KeyEvent.KEYCODE_F) {
            if (evento.getAction() == KeyEvent.ACTION_DOWN && evento.getRepeatCount() == 0) {
                try {
                    alternarMouse();
                } catch (RemoteException e) {
                    injetor = null;
                }
            }
            return true;
        }
        if (!jogando || injetor == null || (!direcao && tecla == null)) {
            return false;
        }
        boolean apertou = evento.getAction() == KeyEvent.ACTION_DOWN;
        if (apertou && evento.getRepeatCount() > 0) return true;
        try {
            if (direcao) {
                if (apertou) apertadas.add(codigo);
                else apertadas.remove(codigo);
                atualizarJoystick();
            } else {
                // Cada tecla é um dedo diferente, que fica na tela enquanto ela estiver apertada
                int id = botoes.indexOfKey(codigo) + 1;
                if (apertou) {
                    float[] c = centro(tecla);
                    injetor.baixar(id, c[0], c[1]);
                } else {
                    injetor.soltar(id);
                }
            }
        } catch (RemoteException e) {
            injetor = null;
        }
        return true;
    }

    private void atualizarJoystick() throws RemoteException {
        float dx = (apertadas.contains(KeyEvent.KEYCODE_D) ? 1 : 0)
                - (apertadas.contains(KeyEvent.KEYCODE_A) ? 1 : 0);
        float dy = (apertadas.contains(KeyEvent.KEYCODE_S) ? 1 : 0)
                - (apertadas.contains(KeyEvent.KEYCODE_W) ? 1 : 0);
        if (dx == 0 && dy == 0) {
            injetor.soltar(ID_JOYSTICK);
            joystickAtivo = false;
            return;
        }
        float[] c = centro(botoes.get(0));
        if (!joystickAtivo) {
            injetor.baixar(ID_JOYSTICK, c[0], c[1]);
            joystickAtivo = true;
        }
        float tamanho = (float) Math.hypot(dx, dy);
        injetor.mover(ID_JOYSTICK,
                Math.max(1, c[0] + dx / tamanho * RAIO),
                Math.max(1, c[1] + dy / tamanho * RAIO));
    }

    private float[] centro(View botao) {
        int[] canto = new int[2];
        botao.getLocationOnScreen(canto);
        return new float[]{canto[0] + botao.getWidth() / 2f, canto[1] + botao.getHeight() / 2f};
    }

    private void soltarTudo() {
        apertadas.clear();
        joystickAtivo = false;
        mousePreso = false;
        try {
            if (injetor != null) {
                injetor.desligarMouse();
                injetor.soltarTudo();
            }
        } catch (RemoteException e) {
            injetor = null;
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent evento) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        soltarTudo();
        for (int i = 0; i < botoes.size(); i++) janelas.removeView(botoes.valueAt(i));
        if (modo != null) janelas.removeView(modo);
        super.onDestroy();
    }
}
