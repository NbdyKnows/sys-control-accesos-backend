package com.estaciona.api.modules.zonas;

import com.estaciona.api.modules.zonas.dto.ZonaFiltroRequest;
import com.estaciona.api.modules.zonas.dto.ZonaRequest;
import com.estaciona.api.modules.zonas.dto.ZonaResumenProjection;
import com.estaciona.api.modules.zonas.dto.ZonaResponse;
import com.estaciona.api.modules.zonas.dto.ZonaUpdateEstadoRequest;
import com.estaciona.api.modules.zonas.dto.ZonaUpdateRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Contrato del servicio de zonas de estacionamiento.
 */
public interface ZonaService {

    ZonaResponse crearZona(ZonaRequest request);

    /** Actualiza nombre, aforo y tipo de una zona existente. (HU-012) */
    ZonaResponse actualizarZona(Integer id, ZonaUpdateRequest request);

    /** Cambia el estado operativo de una zona (activa/cerrada). (HU-012) */
    ZonaResponse actualizarEstado(Integer id, ZonaUpdateEstadoRequest request);

    /** Lista y filtra zonas habilitadas con paginación. (HU-011) */
    Page<ZonaResumenProjection> consultarZonas(ZonaFiltroRequest filtro, Pageable pageable);
}
