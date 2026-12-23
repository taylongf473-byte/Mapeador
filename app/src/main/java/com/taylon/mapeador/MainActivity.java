package com.taylon.mapeador;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.widget.Toast;

import rikka.shizuku.Shizuku;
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
        texto.setText("Mapeador 0.3 - Free Fire\n\n"
                + "Antes: inicie o Shizuku e toque em Permitir Shizuku.\n\n"
                + "1. Toque no botão abaixo e ative o Mapeador.\n"
                + "2. Abra o Free Fire e ajuste os botões, se precisar.\n"
                + "3. Toque em MOVER para mudar para JOGAR.\n"
                + "4. Para ajustar de novo, toque em JOGAR.\n");

        Button botao = new Button(this);
        botao.setText("Abrir acessibilidade");
        botao.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        Button shizuku = new Button(this);
        shizuku.setText("Permitir Shizuku");
        shizuku.setOnClickListener(v -> {
            if (!Shizuku.pingBinder()) {
                avisar("O Shizuku não está em execução.");
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1);
            } else {
                avisar("Shizuku já está permitido.");
            }
        });

        tela.addView(texto);
        tela.addView(shizuku);
        tela.addView(botao);
        setContentView(tela);
    }

    private void avisar(String mensagem) {
        Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show();
    }
}
