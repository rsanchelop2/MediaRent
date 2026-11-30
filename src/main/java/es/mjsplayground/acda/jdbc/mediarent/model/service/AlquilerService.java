package es.mjsplayground.acda.jdbc.mediarent.model.service;

import es.mjsplayground.acda.jdbc.mediarent.config.Database;
import es.mjsplayground.acda.jdbc.mediarent.model.dto.AlquilerResumen;
import es.mjsplayground.acda.jdbc.mediarent.model.entity.Alquiler;
import es.mjsplayground.acda.jdbc.mediarent.model.entity.Material;
import es.mjsplayground.acda.jdbc.mediarent.model.repository.JdbcAlquilerRepository;
import es.mjsplayground.acda.jdbc.mediarent.model.repository.JdbcMaterialRepository;
import es.mjsplayground.acda.jdbc.mediarent.model.repository.PersistenciaException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Coordina el registro, consulta y devolución de alquileres. */
public final class AlquilerService {
    private static final Logger LOG = LoggerFactory.getLogger(AlquilerService.class);

    private final Database database;
    private final JdbcMaterialRepository materiales = new JdbcMaterialRepository();
    private final JdbcAlquilerRepository alquileres = new JdbcAlquilerRepository();

    public AlquilerService(Database database) {
        this.database = database;
    }

    public long registrarAlquiler(long materialId, int cantidad, int dias) {
        validarId(materialId, "material");
        if (cantidad <= 0) {
            throw new ReglaNegocioException("Las unidades alquiladas deben ser positivas.");
        }
        if (dias < 1 || dias > 30) {
            throw new ReglaNegocioException("La duración debe estar entre 1 y 30 días.");
        }

        long id = enTransaccion("registrar el alquiler", conexion -> {
            Material material = materiales.buscarPorId(conexion, materialId);
            if (material == null) {
                throw new ReglaNegocioException("El material seleccionado no existe.");
            }
            if (cantidad > material.unidadesDisponibles()) {
                throw new ReglaNegocioException(
                        "No hay unidades disponibles suficientes para este alquiler.");
            }

            long totalCentimos;
            try {
                totalCentimos = Math.multiplyExact(
                        Math.multiplyExact(material.tarifaCentimos(), (long) cantidad), (long) dias);
            } catch (ArithmeticException desbordamiento) {
                throw new ReglaNegocioException(
                        "El importe total del alquiler excede el límite permitido.");
            }
            if (totalCentimos <= 0) {
                throw new ReglaNegocioException("El importe total del alquiler no es válido.");
            }

            if (materiales.descontarStock(conexion, materialId, cantidad) != 1) {
                throw new ReglaNegocioException(
                        "Las unidades disponibles han cambiado; actualiza el catálogo e inténtalo de nuevo.");
            }
            return alquileres.insertar(
                    conexion, materialId, cantidad, dias, material.tarifaCentimos(), totalCentimos);
        });

        LOG.info("Alquiler registrado: id={}, material={}, unidades={}, días={}",
                id, materialId, cantidad, dias);
        return id;
    }

    public List<AlquilerResumen> listarAlquileres() {
        try (Connection conexion = database.abrir()) {
            return alquileres.listarResumenes(conexion);
        } catch (SQLException fallo) {
            throw falloDePersistencia("consultar el historial de alquileres", fallo);
        }
    }

    public void devolverAlquiler(long alquilerId) {
        validarId(alquilerId, "alquiler");
        enTransaccion("devolver el alquiler", conexion -> {
            Alquiler alquiler = alquileres.buscarPorId(conexion, alquilerId);
            if (alquiler == null) {
                throw new ReglaNegocioException("El alquiler seleccionado no existe.");
            }
            if (alquiler.estado() != Alquiler.Estado.ACTIVO) {
                throw new ReglaNegocioException("Este alquiler ya ha sido devuelto.");
            }
            if (alquileres.marcarDevuelto(conexion, alquilerId) != 1) {
                throw new ReglaNegocioException("El alquiler ya no está activo.");
            }
            if (materiales.reponerStock(conexion, alquiler.materialId(), alquiler.cantidad()) != 1) {
                throw new ReglaNegocioException(
                        "La devolución superaría el máximo de existencias permitido.");
            }
            return null;
        });
        LOG.info("Alquiler devuelto: id={}", alquilerId);
    }

    private void validarId(long id, String tipo) {
        if (id <= 0) {
            throw new ReglaNegocioException("Selecciona un " + tipo + " válido.");
        }
    }

    private <T> T enTransaccion(String operacion, OperacionTransaccional<T> accion) {
        try (Connection conexion = database.abrir()) {
            conexion.setAutoCommit(false);
            try {
                T resultado = accion.ejecutar(conexion);
                conexion.commit();
                return resultado;
            } catch (SQLException | RuntimeException fallo) {
                try {
                    conexion.rollback();
                } catch (SQLException falloRollback) {
                    fallo.addSuppressed(falloRollback);
                }
                throw fallo;
            }
        } catch (SQLException fallo) {
            throw falloDePersistencia(operacion, fallo);
        }
    }

    private PersistenciaException falloDePersistencia(String operacion, SQLException fallo) {
        LOG.error("No se pudo {}", operacion, fallo);
        return new PersistenciaException(
                "No se pudo " + operacion + ". Consulta el registro técnico.", fallo);
    }

    @FunctionalInterface
    private interface OperacionTransaccional<T> {
        T ejecutar(Connection conexion) throws SQLException;
    }
}
