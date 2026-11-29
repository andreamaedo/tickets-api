package cl.duoc.tickets.service;

import cl.duoc.tickets.dto.TicketRequest;
import cl.duoc.tickets.model.EstadoTicket;
import cl.duoc.tickets.model.Ticket;
import cl.duoc.tickets.repository.TicketRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketRepository repo;

    @Mock
    private S3StorageService s3;

    @InjectMocks
    private TicketService ticketService;

    @Test
    void generarTicket_SinEstadoExplicito_QuedaReservadoPorDefecto() {
        TicketRequest request = new TicketRequest(
                "Concierto Rock 2026",
                "usuario@correo.cl",
                "A-12",
                new BigDecimal("35000"),
                null
        );

        when(repo.save(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket ticketGuardado = invocation.getArgument(0);
            ticketGuardado.setId(1L);
            return ticketGuardado;
        });

        Ticket resultado = ticketService.generar(request);

        assertNotNull(resultado);
        assertEquals(EstadoTicket.RESERVADO, resultado.getEstado());
        verify(repo).save(any(Ticket.class));
    }
}