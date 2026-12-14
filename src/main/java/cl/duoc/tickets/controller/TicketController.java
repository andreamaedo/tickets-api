package cl.duoc.tickets.controller;

import cl.duoc.tickets.dto.EstadisticasEvento;
import cl.duoc.tickets.dto.TicketRequest;
import cl.duoc.tickets.dto.TicketUpdateRequest;
import cl.duoc.tickets.model.Ticket;
import cl.duoc.tickets.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService service;

    public TicketController(TicketService service) {
        this.service = service;
    }

    /** 1) Generar tickets (además se envía a la cola 1; si falla, a la cola 2) */
    @PostMapping
    public ResponseEntity<Ticket> generar(@Valid @RequestBody TicketRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.generar(req));
    }

    /** Apoyo: listar tickets (filtros opcionales ?usuario= &evento=) */
    @GetMapping
    public List<Ticket> listar(@RequestParam(required = false) String usuario,
                               @RequestParam(required = false) String evento) {
        return service.listar(usuario, evento);
    }

    /** 2) Subir ticket a S3 */
    @PostMapping("/{id}/s3")
    public Ticket subirAS3(@PathVariable Long id) {
        return service.subirAS3(id);
    }

    /** 3) Descargar tickets por usuario o evento (devuelve un .zip). Rol: Tickets.Descarga */
    @GetMapping("/descargar")
    public ResponseEntity<byte[]> descargar(@RequestParam(required = false) String usuario,
                                            @RequestParam(required = false) String evento) {
        byte[] zip = service.descargarZip(usuario, evento);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tickets.zip\"")
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(zip);
    }

    /** 4) Modificar detalles del ticket */
    @PutMapping("/{id}")
    public Ticket modificar(@PathVariable Long id, @Valid @RequestBody TicketUpdateRequest req) {
        return service.modificar(id, req);
    }

    /** 5) Eliminar ticket específico */
    @DeleteMapping("/{id}")
    public Map<String, String> eliminar(@PathVariable Long id) {
        String cola = service.eliminar(id);
        return Map.of("mensaje", "Ticket " + id + " eliminado (BD y S3)", "colaDestino", cola);
    }

    /** 6) Estadísticas de ventas y reservas por evento (?evento= opcional) */
    @GetMapping("/estadisticas")
    public List<EstadisticasEvento> estadisticas(@RequestParam(required = false) String evento) {
        return service.estadisticas(evento);
    }
}
