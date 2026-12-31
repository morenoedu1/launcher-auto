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
    /** Llena el trazo repitiendo una textura. */
    void pintarTextura(int[] px, int w, int h);
    void ovalo(float cx, float cy, float rx, float ry, int color);
    /** Una luz (o sombra) que se apaga hacia el borde. */
    void brillo(float cx, float cy, float rx, float ry, int color);
    void caja(float x, float y, float w, float h, float r, int color);
    /** Línea con puntas redondas. */
    void raya(float x0, float y0, float x1, float y1, float ancho, int color);
    /** Ángulos en grados, desde la derecha y en sentido horario. */
    void arco(float cx, float cy, float r, float ancho, float desde, float barrido, int color);
    /** alin: 0 izquierda, 1 centro, 2 derecha. La y es el centro del texto. */
    void texto(String s, float x, float y, float tam, boolean negrita, int alin, int color);
    /** Texto centrado en un punto, girado, con borde para que se lea sobre el mapa. */
    void textoGirado(String s, float x, float y, float grados, float tam, int color, int borde);
    float ancho(String s, float tam, boolean negrita);
    /** Igual que texto, con la letra técnica de la hora y los números. */
    void tecno(String s, float x, float y, float tam, int alin, int color);
    float anchoTecno(String s, float tam);
    /** Con qué letra siguen texto y tecno: 0 la de siempre, 1 DM Sans, 2 Crimson, 3 Mono, 4 sin la técnica. */
    void familia(int i);
    /** Una imagen de la carpeta de estilos, estirada a ese rectángulo. */
    void imagen(String nombre, float x, float y, float w, float h);
    /** Una capa de la foto del auto: base, posicion, stop, izquierda o derecha. */
    void auto(String capa, float x, float y, float w, float h);
    /** Ícono del botón i, centrado. */
    void icono(int i, float cx, float cy, float lado);
    /** Tapa del disco cubriendo el rectángulo. Falso si no hay. */
    boolean tapa(float x, float y, float w, float h);
    void recortarCirculo(float cx, float cy, float r);
    /** Recorta al trazo actual. */
    void recortarTrazo();
    void guardar(float dx, float dy, float escala);
    void volver();
}
