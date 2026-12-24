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
import android.widget.ScrollView;
import android.widget.SeekBar;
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
        texto.setText("Mapeador 0.7 - Free Fire\n\n"
                + "Antes: inicie o Shizuku e toque em Permitir Shizuku.\n\n"
                + "1. Toque no botão abaixo e ative o Mapeador.\n"
                + "2. Abra o Free Fire e ajuste os botões, se precisar.\n"
                + "3. Toque em MOVER para mudar para JOGAR.\n"
                + "4. Aperte F para prender ou soltar o mouse.\n"
                + "5. Para ajustar de novo, toque em JOGAR.\n");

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
        sensibilidade(tela, "Sensibilidade horizontal", "sensH", 95);
        sensibilidade(tela, "Sensibilidade vertical", "sensV", 145);
        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(tela);
        rolagem.setFitsSystemWindows(true);
        setContentView(rolagem);
    }

    private void sensibilidade(LinearLayout tela, String nome, String chave, int padrao) {
        TextView rotulo = new TextView(this);
        SeekBar barra = new SeekBar(this);
        barra.setMax(500);
        barra.setMin(10);
        int valor = getSharedPreferences("mapa", MODE_PRIVATE).getInt(chave, padrao);
        barra.setProgress(valor);
        rotulo.setTextSize(16);
        rotulo.setText(nome + ": " + valor);
        barra.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean doUsuario) {
                rotulo.setText(nome + ": " + v);
                getSharedPreferences("mapa", MODE_PRIVATE).edit().putInt(chave, v).apply();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        tela.addView(rotulo);
        tela.addView(barra);
    }

    private void avisar(String mensagem) {
        Toast.makeText(this, mensagem, Toast.LENGTH_LONG).show();
    }
}
