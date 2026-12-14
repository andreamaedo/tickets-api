package cl.duoc.tickets.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topología de RabbitMQ:
 *
 *   productor ──> tickets.exchange ──(ticket.nuevo)──> COLA 1: tickets.cola1
 *                                                         │ si el consumidor rechaza el mensaje
 *                                                         ▼ (Dead Letter Exchange)
 *                 tickets.dlx ───────(ticket.error)──> COLA 2: tickets.cola2.errores
 *
 * Si el productor no logra publicar en la cola 1, también envía el ticket
 * directo a tickets.dlx, así que la cola 2 guarda todos los mensajes con error.
 * Spring (RabbitAdmin) crea el exchange, las colas y los bindings al arrancar.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "tickets.exchange";
    public static final String DLX = "tickets.dlx";
    public static final String COLA_1 = "tickets.cola1";
    public static final String COLA_2 = "tickets.cola2.errores";
    public static final String RK_COLA_1 = "ticket.nuevo";
    public static final String RK_ERROR = "ticket.error";

    @Bean
    public DirectExchange ticketsExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    /** Cola 1: tickets por procesar. Los mensajes rechazados se van al DLX. */
    @Bean
    public Queue cola1() {
        return QueueBuilder.durable(COLA_1)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(RK_ERROR)
                .build();
    }

    /** Cola 2: todos los mensajes con error. */
    @Bean
    public Queue cola2() {
        return QueueBuilder.durable(COLA_2).build();
    }

    @Bean
    public Binding bindingCola1() {
        return BindingBuilder.bind(cola1()).to(ticketsExchange()).with(RK_COLA_1);
    }

    @Bean
    public Binding bindingCola2() {
        return BindingBuilder.bind(cola2()).to(deadLetterExchange()).with(RK_ERROR);
    }

    /** Los mensajes viajan como JSON (se pueden leer en la consola de RabbitMQ). */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
