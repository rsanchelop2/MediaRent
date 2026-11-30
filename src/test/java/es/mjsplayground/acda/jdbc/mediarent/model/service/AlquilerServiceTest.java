package es.mjsplayground.acda.jdbc.mediarent.model.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.mjsplayground.acda.jdbc.mediarent.config.Database;
import es.mjsplayground.acda.jdbc.mediarent.model.dto.AlquilerResumen;
import es.mjsplayground.acda.jdbc.mediarent.model.dto.EstadoAlquiler;
import es.mjsplayground.acda.jdbc.mediarent.model.repository.PersistenciaException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlquilerServiceTest {
    @TempDir
    Path directorio;

    private Database database;
    private MaterialService servicio;

    @BeforeEach
    void prepararBase() throws SQLException {
        database = new Database(directorio.resolve("mediarent.db"));
        database.preparar();
        servicio = new MaterialService(database);
    }

    @Test
    void registraSnapshotDevuelveUnaVezYProtegeHistorial() throws SQLException {
        database.preparar();
        assertEquals(4, contar("material"));

        long id = servicio.registrarAlquiler(1, 2, 3);
        assertTrue(id > 0);
        assertEquals(6, stock(1));

        AlquilerResumen activo = servicio.listarAlquileres().getFirst();
        assertEquals(id, activo.id());
        assertEquals(1, activo.materialId());
        assertEquals("Foco LED", activo.nombreMaterial());
        assertEquals(2, activo.cantidad());
        assertEquals(3, activo.dias());
        assertEquals(1200, activo.tarifaCentimos());
        assertEquals(7200, activo.totalCentimos());
        assertNotNull(activo.fechaRegistro());
        assertEquals(EstadoAlquiler.ACTIVO, activo.estado());

        servicio.cambiarTarifa(1, 2400);
        servicio.devolverAlquiler(id);
        assertEquals(8, stock(1));

        AlquilerResumen devuelto = servicio.listarAlquileres().getFirst();
        assertEquals(1200, devuelto.tarifaCentimos());
        assertEquals(7200, devuelto.totalCentimos());
        assertEquals(activo.fechaRegistro(), devuelto.fechaRegistro());
        assertEquals(EstadoAlquiler.DEVUELTO, devuelto.estado());

        assertThrows(ReglaNegocioException.class, () -> servicio.devolverAlquiler(id));
        assertEquals(8, stock(1));
        assertThrows(ReglaNegocioException.class, () -> servicio.eliminarMaterial(1));
        assertThrows(ReglaNegocioException.class, () -> servicio.registrarAlquiler(1, 1, 31));
        assertThrows(ReglaNegocioException.class, () -> servicio.registrarAlquiler(1, 9, 1));
        assertEquals(1, servicio.listarAlquileres().size());

        assertThrows(SQLException.class, () -> {
            try (Connection conexion = database.abrir();
                 PreparedStatement sentencia = conexion.prepareStatement(
                         "DELETE FROM material WHERE id = ?")) {
                sentencia.setLong(1, 1);
                sentencia.executeUpdate();
            }
        });
    }

    @Test
    void revierteDescuentoSiFallaLaInsercionDelAlquiler() throws SQLException {
        crearTrigger("CREATE TRIGGER falla_alquiler BEFORE INSERT ON alquiler "
                + "BEGIN SELECT RAISE(ABORT, 'fallo preparado'); END");

        PersistenciaException fallo = assertThrows(
                PersistenciaException.class, () -> servicio.registrarAlquiler(1, 2, 3));
        assertTrue(fallo.getCause() instanceof SQLException);
        assertEquals(8, stock(1));
        assertTrue(servicio.listarAlquileres().isEmpty());
    }

    @Test
    void revierteEstadoSiFallaLaReposicionYNoPermiteDesbordarStock() throws SQLException {
        long id = servicio.registrarAlquiler(1, 2, 3);
        crearTrigger("CREATE TRIGGER falla_reposicion BEFORE UPDATE OF stock ON material "
                + "WHEN NEW.stock > OLD.stock "
                + "BEGIN SELECT RAISE(ABORT, 'fallo preparado'); END");

        PersistenciaException fallo = assertThrows(
                PersistenciaException.class, () -> servicio.devolverAlquiler(id));
        assertTrue(fallo.getCause() instanceof SQLException);
        assertEquals(6, stock(1));
        assertEquals(EstadoAlquiler.ACTIVO, servicio.listarAlquileres().getFirst().estado());

        quitarTrigger("falla_reposicion");
        try (Connection conexion = database.abrir();
             PreparedStatement sentencia =
                     conexion.prepareStatement("UPDATE material SET stock = ? WHERE id = ?")) {
            sentencia.setInt(1, Integer.MAX_VALUE);
            sentencia.setLong(2, 1);
            sentencia.executeUpdate();
        }

        assertThrows(ReglaNegocioException.class, () -> servicio.devolverAlquiler(id));
        assertEquals(Integer.MAX_VALUE, stock(1));
        assertEquals(EstadoAlquiler.ACTIVO, servicio.listarAlquileres().getFirst().estado());
    }

    private int stock(long materialId) throws SQLException {
        try (Connection conexion = database.abrir();
             PreparedStatement consulta =
                     conexion.prepareStatement("SELECT stock FROM material WHERE id = ?")) {
            consulta.setLong(1, materialId);
            try (var resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    throw new SQLException("No se encontró el material de prueba.");
                }
                return resultado.getInt(1);
            }
        }
    }

    private int contar(String tabla) throws SQLException {
        if (!List.of("material", "alquiler").contains(tabla)) {
            throw new IllegalArgumentException("Tabla de prueba no permitida.");
        }
        try (Connection conexion = database.abrir();
             Statement sentencia = conexion.createStatement();
             var resultado = sentencia.executeQuery("SELECT count(*) FROM " + tabla)) {
            resultado.next();
            return resultado.getInt(1);
        }
    }

    private void crearTrigger(String sql) throws SQLException {
        try (Connection conexion = database.abrir();
             Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }

    private void quitarTrigger(String nombre) throws SQLException {
        try (Connection conexion = database.abrir();
             Statement sentencia = conexion.createStatement()) {
            sentencia.execute("DROP TRIGGER " + nombre);
        }
    }
}
