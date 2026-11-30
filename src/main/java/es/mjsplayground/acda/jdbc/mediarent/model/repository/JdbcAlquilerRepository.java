package es.mjsplayground.acda.jdbc.mediarent.model.repository;

import es.mjsplayground.acda.jdbc.mediarent.model.dto.AlquilerResumen;
import es.mjsplayground.acda.jdbc.mediarent.model.dto.EstadoAlquiler;
import es.mjsplayground.acda.jdbc.mediarent.model.entity.Alquiler;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Acceso JDBC al historial de alquileres con conexiones prestadas por el servicio. */
public final class JdbcAlquilerRepository {
    public long insertar(Connection conexion, long materialId, int cantidad, int dias,
                         long tarifaDiariaCentimos, long totalCentimos) throws SQLException {
        String sql = """
                INSERT INTO alquiler
                    (material_id, cantidad, dias, tarifa_diaria_centimos, total_centimos, estado)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement sentencia =
                     conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            sentencia.setLong(1, materialId);
            sentencia.setInt(2, cantidad);
            sentencia.setInt(3, dias);
            sentencia.setLong(4, tarifaDiariaCentimos);
            sentencia.setLong(5, totalCentimos);
            sentencia.setString(6, Alquiler.Estado.ACTIVO.name());
            if (sentencia.executeUpdate() != 1) {
                throw new SQLException("No se insertó el alquiler.");
            }
            try (ResultSet claves = sentencia.getGeneratedKeys()) {
                if (claves.next()) {
                    return claves.getLong(1);
                }
                throw new SQLException("No se obtuvo el identificador del alquiler.");
            }
        }
    }

    public Alquiler buscarPorId(Connection conexion, long id) throws SQLException {
        String sql = """
                SELECT id, material_id, cantidad, dias, tarifa_diaria_centimos,
                       total_centimos, fecha_registro, estado
                FROM alquiler
                WHERE id = ?
                """;
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setLong(1, id);
            try (ResultSet resultado = consulta.executeQuery()) {
                return resultado.next() ? leerAlquiler(resultado) : null;
            }
        }
    }

    /** Devuelve el historial completo junto al nombre actual del material. */
    public List<AlquilerResumen> listarResumenes(Connection conexion) throws SQLException {
        String sql = """
                SELECT a.id, a.material_id, m.nombre AS nombre_material, a.cantidad, a.dias,
                       a.tarifa_diaria_centimos, a.total_centimos, a.fecha_registro, a.estado
                FROM alquiler a
                JOIN material m ON m.id = a.material_id
                ORDER BY a.fecha_registro DESC, a.id DESC
                """;
        List<AlquilerResumen> historial = new ArrayList<>();
        try (PreparedStatement consulta = conexion.prepareStatement(sql);
             ResultSet resultado = consulta.executeQuery()) {
            while (resultado.next()) {
                historial.add(new AlquilerResumen(
                        resultado.getLong("id"),
                        resultado.getLong("material_id"),
                        resultado.getString("nombre_material"),
                        resultado.getInt("cantidad"),
                        resultado.getInt("dias"),
                        resultado.getLong("tarifa_diaria_centimos"),
                        resultado.getLong("total_centimos"),
                        LocalDateTime.parse(resultado.getString("fecha_registro")),
                        EstadoAlquiler.valueOf(resultado.getString("estado"))));
            }
        }
        return historial;
    }

    /** Cambia el estado solo si el alquiler sigue activo. */
    public int marcarDevuelto(Connection conexion, long id) throws SQLException {
        String sql = "UPDATE alquiler SET estado = ? WHERE id = ? AND estado = ?";
        try (PreparedStatement sentencia = conexion.prepareStatement(sql)) {
            sentencia.setString(1, Alquiler.Estado.DEVUELTO.name());
            sentencia.setLong(2, id);
            sentencia.setString(3, Alquiler.Estado.ACTIVO.name());
            return sentencia.executeUpdate();
        }
    }

    private Alquiler leerAlquiler(ResultSet resultado) throws SQLException {
        return new Alquiler(
                resultado.getLong("id"),
                resultado.getLong("material_id"),
                resultado.getInt("cantidad"),
                resultado.getInt("dias"),
                resultado.getLong("tarifa_diaria_centimos"),
                resultado.getLong("total_centimos"),
                LocalDateTime.parse(resultado.getString("fecha_registro")),
                Alquiler.Estado.valueOf(resultado.getString("estado")));
    }
}
