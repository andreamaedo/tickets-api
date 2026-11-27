package cl.duoc.tickets.dto;

import java.math.BigDecimal;

public record EstadisticasEvento(
        String evento,
        long totalTickets,
        long reservados,
        long vendidos,
        BigDecimal montoVendido,
        BigDecimal montoReservado
) {}
