package ar.launcherauto.radares.nucleo;

/** Un radar o cámara visto por el avisador. */
public final class Zona {
    public final double lat, lon, rumbo;
    public final int limite;
    public final boolean camara;
    /** Cuántos de los avisos ya se dijeron en esta pasada. */
    int fase;
    /** La máxima que se dijo: si hay dos juntos, puede ser la del otro. */
    int dicho;

    /** rumbo: hacia dónde van los autos que controla, o NaN si son los dos lados. limite: 0 si no se sabe. */
    public Zona(double lat, double lon, double rumbo, int limite, boolean camara) {
        this.lat = lat;
        this.lon = lon;
        this.rumbo = rumbo;
        this.limite = limite;
        this.camara = camara;
    }
}
