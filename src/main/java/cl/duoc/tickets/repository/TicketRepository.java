package cl.duoc.tickets.repository;

import cl.duoc.tickets.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findByUsuarioIgnoreCase(String usuario);

    List<Ticket> findByEventoIgnoreCase(String evento);

    List<Ticket> findByUsuarioIgnoreCaseAndEventoIgnoreCase(String usuario, String evento);
}
