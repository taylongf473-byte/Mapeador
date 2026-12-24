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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.view.Display;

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
    private TextView engrenagem;
    private View painel;
    private boolean jogando = false;
    private final SparseArray<float[]> centros = new SparseArray<>();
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
            float[] config = new float[21];
            config[0] = largura;
            config[1] = altura;
            // CAM, Tiro, Mira, Item1, Item2 e Item3, nesta ordem
            for (int i = 0; i < 6; i++) {
                float[] c = centros.get(-1 - i);
                config[2 + i * 2] = c[0];
                config[3 + i * 2] = c[1];
            }
            config[14] = salvo.getInt("sensH", 95);
            config[15] = salvo.getInt("sensV", 145);
            config[16] = salvo.getInt("tiroH", 100);
            config[17] = salvo.getInt("tiroV", 100);
            config[18] = salvo.getInt("hz", 120);
            config[19] = salvo.getInt("suavizar", 0);
            config[20] = salvo.getInt("arrastarTiro", 0);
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
                .version(7), conexao);
    }

    @Override
    protected void onServiceConnected() {
        janelas = (WindowManager) getSystemService(WINDOW_SERVICE);
        conectarShizuku();
        montarTela();
    }

    private void montarTela() {
        DisplayMetrics tela = new DisplayMetrics();
        janelas.getDefaultDisplay().getRealMetrics(tela);
        largura = Math.max(tela.widthPixels, tela.heightPixels);
        altura = Math.min(tela.widthPixels, tela.heightPixels);

        for (Object[] t : TECLAS) {
            criarTecla((String) t[0], (Integer) t[1],
                    (Integer) t[2] / 2400f, (Integer) t[3] / 1080f);
        }

        modo = criarBotao("MOVER", GradientDrawable.RECTANGLE);
        modo.setOnClickListener(v -> alternarModo());
        janelas.addView(modo, criarPosicao(180, 80, largura * 2 / 5, 0));

        engrenagem = criarBotao("AJUSTES", GradientDrawable.RECTANGLE);
        engrenagem.setOnClickListener(v -> alternarPainel());
        janelas.addView(engrenagem, criarPosicao(180, 80, largura * 2 / 5 + 200, 0));
    }

    private void desmontarTela() {
        fecharPainel();
        for (int i = 0; i < botoes.size(); i++) janelas.removeView(botoes.valueAt(i));
        botoes.clear();
        if (modo != null) janelas.removeView(modo);
        if (engrenagem != null) janelas.removeView(engrenagem);
        modo = null;
        engrenagem = null;
    }

    private void fecharPainel() {
        if (painel != null) janelas.removeView(painel);
        painel = null;
    }

    private void alternarPainel() {
        if (painel != null) {
            fecharPainel();
            return;
        }
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        lista.setBackgroundColor(0xEE111111);
        lista.setPadding(20, 20, 20, 20);
        ajuste(lista, "Sensi horizontal", "sensH", 95, 10, 500, 5);
        ajuste(lista, "Sensi vertical", "sensV", 145, 10, 500, 5);
        ajuste(lista, "Atirando: lado %", "tiroH", 100, 0, 200, 10);
        ajuste(lista, "Atirando: cima %", "tiroV", 100, 0, 300, 10);
        ajuste(lista, "Suavizar tremor %", "suavizar", 0, 0, 80, 10);
        ajuste(lista, "Hz do mouse", "hz", 120, 60, 240, 30);

        SharedPreferences salvo = getSharedPreferences("mapa", MODE_PRIVATE);
        TextView puxada = criarBotao(nomePuxada(salvo.getInt("arrastarTiro", 0)),
                GradientDrawable.RECTANGLE);
        puxada.setOnClickListener(v -> {
            int novoModo = 1 - salvo.getInt("arrastarTiro", 0);
            salvo.edit().putInt("arrastarTiro", novoModo).apply();
            puxada.setText(nomePuxada(novoModo));
        });
        lista.addView(puxada, new LinearLayout.LayoutParams(570, 85));

        TextView titulo = new TextView(this);
        titulo.setTextColor(Color.WHITE);
        titulo.setText("Resolução (feche e abra o jogo depois)");
        lista.addView(titulo);
        LinearLayout linha = new LinearLayout(this);
        for (int porcento : new int[]{100, 85, 75}) {
            TextView b = criarBotao(porcento == 100 ? "Normal" : porcento + "%",
                    GradientDrawable.RECTANGLE);
            b.setOnClickListener(v -> mudarResolucao(porcento));
            linha.addView(b, new LinearLayout.LayoutParams(190, 90));
        }
        lista.addView(linha);

        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(lista);
        painel = rolagem;
        janelas.addView(painel, criarPosicao(620, altura - 100, largura / 2 - 310, 90));
    }

    private String nomePuxada(int modoTiro) {
        return modoTiro == 1 ? "Puxada: pelo botão de tiro" : "Puxada: pela câmera";
    }

    private void ajuste(LinearLayout lista, String nome, String chave, int padrao,
                        int minimo, int maximo, int passo) {
        SharedPreferences salvo = getSharedPreferences("mapa", MODE_PRIVATE);
        LinearLayout linha = new LinearLayout(this);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        TextView rotulo = new TextView(this);
        rotulo.setTextColor(Color.WHITE);
        rotulo.setText(nome + ": " + salvo.getInt(chave, padrao));
        linha.addView(rotulo, new LinearLayout.LayoutParams(360, 85));
        for (int sinal : new int[]{-1, 1}) {
            TextView b = criarBotao(sinal < 0 ? "-" : "+", GradientDrawable.RECTANGLE);
            b.setOnClickListener(v -> {
                int valor = salvo.getInt(chave, padrao) + sinal * passo;
                valor = Math.max(minimo, Math.min(maximo, valor));
                salvo.edit().putInt(chave, valor).apply();
                rotulo.setText(nome + ": " + valor);
            });
            linha.addView(b, new LinearLayout.LayoutParams(105, 75));
        }
        lista.addView(linha);
    }

    private void mudarResolucao(int porcento) {
        if (injetor == null) {
            Toast.makeText(this, "Shizuku não conectado.", Toast.LENGTH_LONG).show();
            return;
        }
        Display.Mode tela = janelas.getDefaultDisplay().getMode();
        try {
            if (porcento == 100) {
                injetor.resolucao(0, 0, 0);
            } else {
                // Mesma proporção da tela, para os botões continuarem no lugar
                injetor.resolucao(tela.getPhysicalWidth() * porcento / 100,
                        tela.getPhysicalHeight() * porcento / 100,
                        DisplayMetrics.DENSITY_DEVICE_STABLE * porcento / 100);
            }
        } catch (RemoteException e) {
            injetor = null;
        }
        fecharPainel();
        new android.os.Handler(getMainLooper()).postDelayed(() -> {
            desmontarTela();
            montarTela();
        }, 1500);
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
        modo.setAlpha(jogando ? 0.4f : 1f);
        fecharPainel();
        engrenagem.setVisibility(jogando ? View.GONE : View.VISIBLE);
        centros.clear();
        for (int i = 0; i < botoes.size(); i++) {
            TextView botao = botoes.valueAt(i);
            if (jogando) centros.put(botoes.keyAt(i), centro(botao));
            botao.setVisibility(jogando ? View.GONE : View.VISIBLE);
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
                    float[] c = centros.get(codigo);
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
        float[] c = centros.get(0);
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
        desmontarTela();
        super.onDestroy();
    }
}
