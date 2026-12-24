package com.taylon.mapeador;

interface IInjetor {
    void destroy() = 16777114;
    oneway void baixar(int id, float x, float y) = 1;
    oneway void mover(int id, float x, float y) = 2;
    oneway void soltar(int id) = 3;
    oneway void soltarTudo() = 4;
    boolean ligarMouse(String biblioteca, in float[] config) = 5;
    void desligarMouse() = 6;
    void resolucao(int largura, int altura, int densidade) = 7;
}
