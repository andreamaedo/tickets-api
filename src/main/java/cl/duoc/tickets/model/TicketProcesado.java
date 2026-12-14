package cl.duoc.tickets.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Tabla NUEVA en Oracle Cloud (distinta a TICKETS): guarda cada mensaje
 * que el consumidor sacó de la cola 1 y procesó correctamente.
 */
@Entity
@Table(name = "TICKETS_PROCESADOS")
public class TicketProcesado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long ticketId;

    @Column(nullable = false, length = 20)
    private String accion;

    @Column(nullable = false)
    private String evento;

    @Column(nullable = false)
    private String usuario;

    private String asiento;

    private BigDecimal precio;

    @Column(length = 20)
    private String estado;

    /** Cuándo el productor dejó el mensaje en la cola 1. */
    private LocalDateTime fechaEnvio;

    /** Cuándo el consumidor lo guardó en Oracle. */
    private LocalDateTime fechaProcesado;

    @PrePersist
    void alCrear() {
        if (fechaProcesado == null) fechaProcesado = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public String getAccion() { return accion; }
    public void setAccion(String accion) { this.accion = accion; }
    public String getEvento() { return evento; }
    public void setEvento(String evento) { this.evento = evento; }
    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }
    public String getAsiento() { return asiento; }
    public void setAsiento(String asiento) { this.asiento = asiento; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public LocalDateTime getFechaEnvio() { return fechaEnvio; }
    public void setFechaEnvio(LocalDateTime fechaEnvio) { this.fechaEnvio = fechaEnvio; }
    public LocalDateTime getFechaProcesado() { return fechaProcesado; }
    public void setFechaProcesado(LocalDateTime fechaProcesado) { this.fechaProcesado = fechaProcesado; }
}
