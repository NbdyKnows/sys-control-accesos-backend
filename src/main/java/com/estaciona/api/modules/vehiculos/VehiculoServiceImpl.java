package com.estaciona.api.modules.vehiculos;

import com.estaciona.api.common.exception.DuplicateResourceException;
import com.estaciona.api.common.exception.ResourceNotFoundException;
import com.estaciona.api.modules.accesos.AccesoVehicularRepository;
import com.estaciona.api.modules.usuarios.UsuarioRepository;
import com.estaciona.api.modules.usuarios.entity.Usuario;
import com.estaciona.api.modules.vehiculos.dto.VehiculoBuscadoProjection;
import com.estaciona.api.modules.vehiculos.dto.VehiculoRequest;
import com.estaciona.api.modules.vehiculos.dto.VehiculoResponse;
import com.estaciona.api.modules.vehiculos.dto.VehiculoResponse.PropietarioResumen;
import com.estaciona.api.modules.vehiculos.dto.VehiculoResumenProjection;
import com.estaciona.api.modules.vehiculos.dto.VehiculoUpdateRequest;
import com.estaciona.api.modules.vehiculos.eliminacion.VehiculoEliminacionValidationStrategy;
import com.estaciona.api.modules.vehiculos.entity.Vehiculo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Lógica de negocio para el registro y gestión de vehículos.
 */
@Service
public class VehiculoServiceImpl implements VehiculoService {

    private final VehiculoRepository vehiculoRepository;
    private final UsuarioRepository usuarioRepository;
    private final VehiculoFactory vehiculoFactory;
    private final AccesoVehicularRepository accesoRepository;
    private final List<VehiculoEliminacionValidationStrategy> eliminacionStrategies;

    public VehiculoServiceImpl(VehiculoRepository vehiculoRepository,
                               UsuarioRepository usuarioRepository,
                               VehiculoFactory vehiculoFactory,
                               AccesoVehicularRepository accesoRepository,
                               List<VehiculoEliminacionValidationStrategy> eliminacionStrategies) {
        this.vehiculoRepository = vehiculoRepository;
        this.usuarioRepository = usuarioRepository;
        this.vehiculoFactory = vehiculoFactory;
        this.accesoRepository = accesoRepository;
        this.eliminacionStrategies = eliminacionStrategies;
    }

    @Override
    @Transactional
    public VehiculoResponse registrarVehiculo(VehiculoRequest request, UUID usuarioAutenticadoId) {
        // 1. Cargar el propietario
        Usuario propietario = usuarioRepository.findById(usuarioAutenticadoId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", usuarioAutenticadoId));

        // 2. Validar unicidad de placa
        String placaNormalizada = request.placa().toUpperCase().trim().replace(" ", "");
        if (vehiculoRepository.existsByPlacaIgnoreCase(placaNormalizada)) {
            throw new DuplicateResourceException("Vehículo", "placa", placaNormalizada);
        }

        // 3. Construir vía Factory y persistir
        Vehiculo vehiculo = vehiculoFactory.crear(request, propietario);
        Vehiculo vehiculoPersistido = vehiculoRepository.save(vehiculo);
        return toResponse(vehiculoPersistido);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehiculoResumenProjection> consultarMisVehiculos(UUID usuarioId) {
        return vehiculoRepository.findByUsuarioIdAndEnabledTrue(usuarioId);
    }

    @Override
    @Transactional(readOnly = true)
    public VehiculoBuscadoProjection buscarPorPlaca(String placa) {
        String placaNormalizada = placa.toUpperCase().trim().replace(" ", "");
        return vehiculoRepository.findBuscadoByPlacaIgnoreCase(placaNormalizada)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo no encontrado con placa: " + placa));
    }

    @Override
    @Transactional
    public VehiculoResponse actualizarVehiculo(UUID id, UUID usuarioId, VehiculoUpdateRequest request) {
        // 1. Cargar vehículo (404 si no existe)
        Vehiculo vehiculo = vehiculoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo", id));

        // 2. Validar que el usuario sea el propietario y que el vehículo esté habilitado
        // Reutilizamos las strategies de eliminación para estas validaciones comunes
        for (VehiculoEliminacionValidationStrategy strategy : eliminacionStrategies) {
            // Solo aplicamos ExistEliminacion y PropietarioEliminacion — no la de acceso activo
            if (!(strategy instanceof com.estaciona.api.modules.vehiculos.eliminacion.VehiculoSinAccesoActivoEliminacionStrategy)) {
                strategy.validar(vehiculo, usuarioId, accesoRepository);
            }
        }

        // 3. Actualizar solo los campos permitidos (la placa es INMUTABLE)
        vehiculo.setTipo(request.tipo());
        vehiculo.setMarcaModelo(request.marcaModelo());
        vehiculo.setColor(request.color());

        Vehiculo actualizado = vehiculoRepository.save(vehiculo);
        return toResponse(actualizado);
    }

    @Override
    @Transactional
    public void eliminarVehiculo(UUID id, UUID usuarioId) {
        // 1. Cargar vehículo (404 si no existe)
        Vehiculo vehiculo = vehiculoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vehículo", id));

        // 2. Ejecutar todas las estrategias de validación
        for (VehiculoEliminacionValidationStrategy strategy : eliminacionStrategies) {
            strategy.validar(vehiculo, usuarioId, accesoRepository);
        }

        // 3. Soft delete
        vehiculo.setEnabled(false);
        vehiculoRepository.save(vehiculo);
    }

    /** Mapeo manual: Vehiculo → VehiculoResponse. */
    private VehiculoResponse toResponse(Vehiculo vehiculo) {
        PropietarioResumen propietario = new PropietarioResumen(
                vehiculo.getUsuario().getId(),
                vehiculo.getUsuario().getNombreCompleto()
        );
        return new VehiculoResponse(
                vehiculo.getId(),
                vehiculo.getTipo(),
                vehiculo.getPlaca(),
                vehiculo.getMarcaModelo(),
                vehiculo.getColor(),
                vehiculo.isEnabled(),
                propietario
        );
    }
}
