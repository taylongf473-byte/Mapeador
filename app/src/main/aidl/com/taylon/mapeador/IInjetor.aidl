package com.taylon.mapeador;

interface IInjetor {
    void destroy() = 16777114;
    oneway void baixar(int id, float x, float y) = 1;
    oneway void mover(int id, float x, float y) = 2;
    oneway void soltar(int id) = 3;
    oneway void soltarTudo() = 4;
}
