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

    @Override
    public void destroy() {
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
