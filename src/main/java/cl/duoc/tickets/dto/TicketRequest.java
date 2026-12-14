package cl.duoc.tickets.dto;

import cl.duoc.tickets.model.EstadoTicket;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Datos que se envían en el body (JSON) para generar un ticket.
 * simularError (opcional): true para que el mensaje falle al procesarse y termine en la cola 2.
 */
public record TicketRequest(
        @NotBlank String evento,
        @NotBlank String usuario,
        String asiento,
        @NotNull @PositiveOrZero BigDecimal precio,
        EstadoTicket estado,
        Boolean simularError
) {}
