package es.mjsplayground.acda.jdbc.mediarent.model.entity;

import java.time.LocalDateTime;

/** Snapshot of the rental terms and its current status. */
public record Alquiler(long id, long materialId, int cantidad, int dias,
                       long tarifaDiariaCentimos, long totalCentimos,
                       LocalDateTime fechaRegistro, Estado estado) {
    public enum Estado {
        ACTIVO,
        DEVUELTO
    }
}
