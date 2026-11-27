package es.mjsplayground.acda.jdbc.mediarent.model.entity;

public class Alquiler {

    public enum Estado {
        ACTIVO,
        DEVUELTO
    }

    private int id_alquiler;
    private int id_producto;
    private int unidades, dias;
    private double tarifa_diaria, importe_total;
    private String fecha_registro;
    private Estado estado;

    public Alquiler() {
    }

    public Alquiler(int id_alquiler, int id_producto, int unidades, int dias,
                    double tarifa_diaria, double importe_total, String fecha_registro, Estado estado) {
        this.id_alquiler = id_alquiler;
        this.id_producto = id_producto;
        this.unidades = unidades;
        this.dias = dias;
        this.tarifa_diaria = tarifa_diaria;
        this.importe_total = importe_total;
        this.fecha_registro = fecha_registro;
        this.estado = estado;
    }

    //region Getter & Setters

    public int getId_alquiler() {
        return id_alquiler;
    }

    public void setId_alquiler(int id_alquiler) {
        this.id_alquiler = id_alquiler;
    }

    public int getId_producto() {
        return id_producto;
    }

    public void setId_producto(int id_producto) {
        this.id_producto = id_producto;
    }

    public int getUnidades() {
        return unidades;
    }

    public void setUnidades(int unidades) {
        this.unidades = unidades;
    }

    public int getDias() {
        return dias;
    }

    public void setDias(int dias) {
        this.dias = dias;
    }

    public double getTarifa_diaria() {
        return tarifa_diaria;
    }

    public void setTarifa_diaria(double tarifa_diaria) {
        this.tarifa_diaria = tarifa_diaria;
    }

    public double getImporte_total() {
        return importe_total;
    }

    public void setImporte_total(double importe_total) {
        this.importe_total = importe_total;
    }

    public String getFecha_registro() {
        return fecha_registro;
    }

    public void setFecha_registro(String fecha_registro) {
        this.fecha_registro = fecha_registro;
    }

    public Estado getEstado() {
        return estado;
    }

    public void setEstado(Estado estado) {
        this.estado = estado;
    }
    //endregion
}
