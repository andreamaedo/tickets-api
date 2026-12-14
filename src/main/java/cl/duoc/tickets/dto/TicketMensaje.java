package cl.duoc.tickets.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Mensaje (JSON) que el productor deja en la cola 1.
 * accion = CREADO, MODIFICADO o ELIMINADO.
 * simularError = true hace que el consumidor falle a propósito (para demostrar la cola 2).
 */
public record TicketMensaje(
        String accion,
        Long ticketId,
        String evento,
        String usuario,
        String asiento,
        BigDecimal precio,
        String estado,
        LocalDateTime fechaEnvio,
        boolean simularError
) {}
