package com.taylon.mapeador;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;

public class MapeadorService extends AccessibilityService {
    private WindowManager janelas;
    private TextView tecla;
    private TextView modo;
    private WindowManager.LayoutParams posTecla;
    private boolean jogando = false;

    @Override
    protected void onServiceConnected() {
        janelas = (WindowManager) getSystemService(WINDOW_SERVICE);
        SharedPreferences salvo = getSharedPreferences("mapa", MODE_PRIVATE);

        tecla = criarBotao("ESPAÇO", GradientDrawable.OVAL);
        posTecla = criarPosicao(180, 180, salvo.getInt("x", 400), salvo.getInt("y", 400));
        tecla.setOnTouchListener(new View.OnTouchListener() {
            private float inicioX, inicioY;
            private int origemX, origemY;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    inicioX = e.getRawX();
                    inicioY = e.getRawY();
                    origemX = posTecla.x;
                    origemY = posTecla.y;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    posTecla.x = origemX + (int) (e.getRawX() - inicioX);
                    posTecla.y = origemY + (int) (e.getRawY() - inicioY);
                    janelas.updateViewLayout(tecla, posTecla);
                } else if (e.getAction() == MotionEvent.ACTION_UP) {
                    getSharedPreferences("mapa", MODE_PRIVATE).edit()
                            .putInt("x", posTecla.x).putInt("y", posTecla.y).apply();
                }
                return true;
            }
        });
        janelas.addView(tecla, posTecla);

        modo = criarBotao("MOVER", GradientDrawable.RECTANGLE);
        modo.setOnClickListener(v -> alternarModo());
        janelas.addView(modo, criarPosicao(200, 100, 0, 100));
    }

    private void alternarModo() {
        jogando = !jogando;
        modo.setText(jogando ? "JOGAR" : "MOVER");
        // No modo JOGAR o toque precisa atravessar o botão e chegar no jogo
        if (jogando) {
            posTecla.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            posTecla.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        posTecla.alpha = jogando ? 0.4f : 1f;
        janelas.updateViewLayout(tecla, posTecla);
    }

    private TextView criarBotao(String nome, int formato) {
        TextView botao = new TextView(this);
        botao.setText(nome);
        botao.setTextColor(Color.WHITE);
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
        return p;
    }

    @Override
    protected boolean onKeyEvent(KeyEvent evento) {
        if (!jogando || evento.getKeyCode() != KeyEvent.KEYCODE_SPACE) {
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
        if (tecla != null) janelas.removeView(tecla);
        if (modo != null) janelas.removeView(modo);
        super.onDestroy();
    }
}
