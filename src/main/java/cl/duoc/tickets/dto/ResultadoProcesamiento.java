package cl.duoc.tickets.dto;

import java.util.List;

/** Respuesta del endpoint que consume la cola 1. */
public record ResultadoProcesamiento(
        int guardadosEnOracle,
        int enviadosACola2,
        int pendientesCola1,
        int mensajesCola2,
        List<String> detalle
) {}
