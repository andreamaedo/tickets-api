package cl.duoc.tickets.messaging;

import cl.duoc.tickets.config.RabbitConfig;
import cl.duoc.tickets.dto.ResultadoProcesamiento;
import cl.duoc.tickets.dto.TicketMensaje;
import cl.duoc.tickets.model.TicketProcesado;
import cl.duoc.tickets.repository.TicketProcesadoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.GetResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * CONSUMIDOR: lo llama el endpoint POST /api/cola/procesar.
 * Saca los mensajes de la cola 1 uno por uno y los guarda en Oracle Cloud
 * (tabla TICKETS_PROCESADOS). Cada mensaje se intenta guardar hasta 3 veces;
 * si sigue fallando se rechaza (basicReject) y RabbitMQ lo mueve solo a la
 * cola 2 gracias al Dead Letter Exchange configurado en la cola 1.
 */
@Component
public class TicketConsumer {

    private static final Logger log = LoggerFactory.getLogger(TicketConsumer.class);
    private static final int MAX_INTENTOS = 3;

    private final RabbitTemplate rabbit;
    private final AmqpAdmin admin;
    private final ObjectMapper objectMapper;
    private final TicketProcesadoRepository repo;

    public TicketConsumer(RabbitTemplate rabbit, AmqpAdmin admin, ObjectMapper objectMapper,
                          TicketProcesadoRepository repo) {
        this.rabbit = rabbit;
        this.admin = admin;
        this.objectMapper = objectMapper;
        this.repo = repo;
    }

    public ResultadoProcesamiento procesarCola1(int maximo) {
        List<String> detalle = new ArrayList<>();
        int[] contadores = new int[2]; // [0] guardados, [1] a cola 2

        for (int i = 0; i < maximo; i++) {
            Boolean habiaMensaje = rabbit.execute(channel -> {
                GetResponse respuesta = channel.basicGet(RabbitConfig.COLA_1, false); // ack manual
                if (respuesta == null) {
                    return false; // cola 1 vacía
                }
                long tag = respuesta.getEnvelope().getDeliveryTag();
                try {
                    TicketMensaje mensaje = objectMapper.readValue(respuesta.getBody(), TicketMensaje.class);
                    TicketProcesado guardado = guardarConReintentos(mensaje);
                    channel.basicAck(tag, false);
                    contadores[0]++;
                    detalle.add("OK: ticket " + mensaje.ticketId() + " (" + mensaje.accion()
                            + ") guardado en Oracle, fila " + guardado.getId());
                } catch (Exception e) {
                    channel.basicReject(tag, false); // requeue=false -> Dead Letter Exchange -> cola 2
                    contadores[1]++;
                    detalle.add("ERROR: " + e.getMessage() + " -> mensaje enviado a " + RabbitConfig.COLA_2);
                    log.warn("[CONSUMIDOR] Mensaje rechazado y enviado a {}: {}", RabbitConfig.COLA_2, e.getMessage());
                }
                return true;
            });
            if (!Boolean.TRUE.equals(habiaMensaje)) {
                break;
            }
        }

        if (detalle.isEmpty()) {
            detalle.add("La cola 1 no tenía mensajes pendientes");
        }
        return new ResultadoProcesamiento(contadores[0], contadores[1],
                contarMensajes(RabbitConfig.COLA_1), contarMensajes(RabbitConfig.COLA_2), detalle);
    }

    private TicketProcesado guardarConReintentos(TicketMensaje m) {
        RuntimeException ultimoError = null;
        for (int intento = 1; intento <= MAX_INTENTOS; intento++) {
            try {
                return guardar(m);
            } catch (RuntimeException e) {
                ultimoError = e;
                log.warn("[CONSUMIDOR] Intento {}/{} falló para ticket {}: {}", intento, MAX_INTENTOS, m.ticketId(), e.getMessage());
            }
        }
        throw ultimoError;
    }

    private TicketProcesado guardar(TicketMensaje m) {
        if (m.simularError()) {
            throw new IllegalStateException("Error simulado al procesar el ticket " + m.ticketId());
        }
        if (m.ticketId() == null || m.evento() == null || m.usuario() == null || m.accion() == null) {
            throw new IllegalArgumentException("Mensaje incompleto, no se puede guardar");
        }
        TicketProcesado p = new TicketProcesado();
        p.setTicketId(m.ticketId());
        p.setAccion(m.accion());
        p.setEvento(m.evento());
        p.setUsuario(m.usuario());
        p.setAsiento(m.asiento());
        p.setPrecio(m.precio());
        p.setEstado(m.estado());
        p.setFechaEnvio(m.fechaEnvio());
        TicketProcesado guardado = repo.save(p);
        log.info("[CONSUMIDOR] Ticket {} ({}) guardado en TICKETS_PROCESADOS con id {}", m.ticketId(), m.accion(), guardado.getId());
        return guardado;
    }

    /** Cantidad de mensajes que hay ahora en una cola (-1 si no se pudo consultar). */
    public int contarMensajes(String cola) {
        Properties props = admin.getQueueProperties(cola);
        if (props == null || props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT) == null) {
            return -1;
        }
        return ((Number) props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT)).intValue();
    }
}
