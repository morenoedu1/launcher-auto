package ar.launcherauto.motor;

/** Lo mínimo que el motor necesita para dibujar, en una pantalla de 1280 x 720. */
public interface Lienzo {
    void empezar();
    void mover(float x, float y);
    void linea(float x, float y);
    void curva(float cx, float cy, float x, float y);
    void cerrar();
    void pintar(int color);
    /** Degradado vertical entre y0 e y1. */
    void pintar(int c0, int c1, float y0, float y1);
    void ovalo(float cx, float cy, float rx, float ry, int color);
    void caja(float x, float y, float w, float h, float r, int color);
    /** Ángulos en grados, desde la derecha y en sentido horario. */
    void arco(float cx, float cy, float r, float ancho, float desde, float barrido, int color);
    /** alin: 0 izquierda, 1 centro, 2 derecha. La y es el centro del texto. */
    void texto(String s, float x, float y, float tam, boolean negrita, int alin, int color);
    float ancho(String s, float tam, boolean negrita);
    /** Ícono del botón i, centrado. */
    void icono(int i, float cx, float cy, float lado);
    void recortarCirculo(float cx, float cy, float r);
    void guardar(float dx, float dy, float escala);
    void volver();
}
