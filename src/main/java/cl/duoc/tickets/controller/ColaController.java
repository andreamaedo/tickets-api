package cl.duoc.tickets.controller;

import cl.duoc.tickets.config.RabbitConfig;
import cl.duoc.tickets.dto.ResultadoProcesamiento;
import cl.duoc.tickets.messaging.TicketConsumer;
import cl.duoc.tickets.model.TicketProcesado;
import cl.duoc.tickets.repository.TicketProcesadoRepository;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cola")
public class ColaController {

    private final TicketConsumer consumer;
    private final TicketProcesadoRepository procesados;

    public ColaController(TicketConsumer consumer, TicketProcesadoRepository procesados) {
        this.consumer = consumer;
        this.procesados = procesados;
    }

    /** 7) Consumir la cola 1 y guardar los tickets en Oracle Cloud (tabla TICKETS_PROCESADOS). */
    @PostMapping("/procesar")
    public ResultadoProcesamiento procesar(@RequestParam(defaultValue = "50") int max) {
        return consumer.procesarCola1(Math.max(1, Math.min(max, 500)));
    }

    /** Apoyo: cuántos mensajes hay en cada cola. */
    @GetMapping("/estado")
    public Map<String, Object> estado() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put(RabbitConfig.COLA_1, consumer.contarMensajes(RabbitConfig.COLA_1));
        r.put(RabbitConfig.COLA_2, consumer.contarMensajes(RabbitConfig.COLA_2));
        return r;
    }

    /** Apoyo: lo que ya quedó guardado en Oracle por el consumidor. */
    @GetMapping("/procesados")
    public List<TicketProcesado> procesados() {
        return procesados.findAllByOrderByIdDesc();
    }
}
