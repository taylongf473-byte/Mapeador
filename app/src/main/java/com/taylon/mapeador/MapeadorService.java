package com.taylon.mapeador;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Path;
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

    @Override
    protected void onServiceConnected() {
        janelas = (WindowManager) getSystemService(WINDOW_SERVICE);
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
        jogando = !jogando;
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
        TextView tecla = botoes.get(evento.getKeyCode());
        if (!jogando || tecla == null) {
            return false;
        }
        if (evento.getAction() == KeyEvent.ACTION_DOWN && evento.getRepeatCount() == 0) {
            int[] canto = new int[2];
            tecla.getLocationOnScreen(canto);
            Path caminho = new Path();
            caminho.moveTo(canto[0] + tecla.getWidth() / 2f, canto[1] + tecla.getHeight() / 2f);
            dispatchGesture(new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(caminho, 0, 50))
                    .build(), null, null);
        }
        return true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent evento) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        for (int i = 0; i < botoes.size(); i++) janelas.removeView(botoes.valueAt(i));
        if (modo != null) janelas.removeView(modo);
        super.onDestroy();
    }
}
