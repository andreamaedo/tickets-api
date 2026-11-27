package cl.duoc.tickets.dto;

import cl.duoc.tickets.model.EstadoTicket;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/** Para modificar: solo se cambian los campos que vengan con valor. */
public record TicketUpdateRequest(
        String evento,
        String usuario,
        String asiento,
        @PositiveOrZero BigDecimal precio,
        EstadoTicket estado
) {}
