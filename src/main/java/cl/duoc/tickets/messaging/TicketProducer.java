package cl.duoc.tickets.messaging;

import cl.duoc.tickets.config.RabbitConfig;
import cl.duoc.tickets.dto.TicketMensaje;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * PRODUCTOR: envía cada ticket a la cola 1.
 * Si RabbitMQ no confirma la entrega (o lanza un error), el ticket se envía
 * a la cola 2 (errores) con el motivo en el header "x-motivo-error".
 */
@Component
public class TicketProducer {

    private static final Logger log = LoggerFactory.getLogger(TicketProducer.class);

    private final RabbitTemplate rabbit;

    public TicketProducer(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    /** @return el nombre de la cola donde quedó el mensaje, o "NO_ENVIADO". */
    public String publicar(TicketMensaje mensaje) {
        try {
            CorrelationData cd = new CorrelationData(UUID.randomUUID().toString());
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RK_COLA_1, mensaje, cd);

            CorrelationData.Confirm confirm = cd.getFuture().get(5, TimeUnit.SECONDS);
            if (confirm.isAck() && cd.getReturned() == null) {
                log.info("[PRODUCTOR] Ticket {} ({}) enviado a {}", mensaje.ticketId(), mensaje.accion(), RabbitConfig.COLA_1);
                return RabbitConfig.COLA_1;
            }
            String motivo = cd.getReturned() != null
                    ? "Mensaje devuelto por RabbitMQ: " + cd.getReturned().getReplyText()
                    : "RabbitMQ no confirmó el mensaje: " + confirm.getReason();
            return enviarACola2(mensaje, motivo);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return enviarACola2(mensaje, "Envío interrumpido");
        } catch (Exception e) {
            return enviarACola2(mensaje, "Error publicando en la cola 1: " + e.getMessage());
        }
    }

    private String enviarACola2(TicketMensaje mensaje, String motivo) {
        log.warn("[PRODUCTOR] Ticket {} falló al ir a la cola 1 ({}). Se envía a {}", mensaje.ticketId(), motivo, RabbitConfig.COLA_2);
        try {
            rabbit.convertAndSend(RabbitConfig.DLX, RabbitConfig.RK_ERROR, mensaje, m -> {
                m.getMessageProperties().setHeader("x-motivo-error", motivo);
                return m;
            });
            return RabbitConfig.COLA_2;
        } catch (Exception e) {
            log.error("[PRODUCTOR] Tampoco se pudo enviar a la cola 2: {}", e.getMessage());
            return "NO_ENVIADO";
        }
    }
}
