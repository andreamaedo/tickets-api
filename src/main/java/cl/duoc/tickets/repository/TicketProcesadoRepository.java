package cl.duoc.tickets.repository;

import cl.duoc.tickets.model.TicketProcesado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketProcesadoRepository extends JpaRepository<TicketProcesado, Long> {

    List<TicketProcesado> findAllByOrderByIdDesc();
}
