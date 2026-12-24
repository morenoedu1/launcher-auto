package ar.launcherauto.motor;

/** Tramo de calle. Coordenadas en 1/200000 de grado, corridas 180 y 90 grados. */
public final class Calle {
    /** 0 autopista, 1 primaria, 2 secundaria, 3 terciaria, 4 común, 5 enlace, 6 de servicio, 7 huella. */
    public int clase;
    public boolean manoUnica, sinAuto, rotonda, tierra;
    public String nombre;
    public int[] x, y;
    public int x0, y0, x1, y1;
}
