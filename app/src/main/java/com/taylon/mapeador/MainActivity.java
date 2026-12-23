package com.taylon.mapeador;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout tela = new LinearLayout(this);
        tela.setOrientation(LinearLayout.VERTICAL);
        tela.setPadding(48, 96, 48, 48);
        tela.setFitsSystemWindows(true);

        TextView texto = new TextView(this);
        texto.setTextSize(18);
        texto.setText("Mapeador 0.2 - Free Fire\n\n"
                + "1. Toque no botão abaixo e ative o Mapeador.\n"
                + "2. Abra o Free Fire e ajuste os botões, se precisar.\n"
                + "3. Toque em MOVER para mudar para JOGAR.\n"
                + "4. Para ajustar de novo, toque em JOGAR.\n");

        Button botao = new Button(this);
        botao.setText("Abrir acessibilidade");
        botao.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        tela.addView(texto);
        tela.addView(botao);
        setContentView(tela);
    }
}
