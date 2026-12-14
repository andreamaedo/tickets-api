package cl.duoc.tickets.service;

import cl.duoc.tickets.dto.EstadisticasEvento;
import cl.duoc.tickets.dto.TicketMensaje;
import cl.duoc.tickets.dto.TicketRequest;
import cl.duoc.tickets.dto.TicketUpdateRequest;
import cl.duoc.tickets.messaging.TicketProducer;
import cl.duoc.tickets.model.EstadoTicket;
import cl.duoc.tickets.model.Ticket;
import cl.duoc.tickets.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class TicketService {

    private final TicketRepository repo;
    private final S3StorageService s3;
    private final TicketProducer producer;

    public TicketService(TicketRepository repo, S3StorageService s3, TicketProducer producer) {
        this.repo = repo;
        this.s3 = s3;
        this.producer = producer;
    }

    // 1) Generar ticket (se guarda y se envía a la cola 1)
    @Transactional
    public Ticket generar(TicketRequest req) {
        Ticket t = new Ticket();
        t.setEvento(req.evento().trim());
        t.setUsuario(req.usuario().trim());
        t.setAsiento(req.asiento());
        t.setPrecio(req.precio());
        t.setEstado(req.estado() == null ? EstadoTicket.RESERVADO : req.estado());
        Ticket guardado = repo.save(t);
        guardado.setColaDestino(producer.publicar(mensaje(guardado, "CREADO", Boolean.TRUE.equals(req.simularError()))));
        return guardado;
    }

    public List<Ticket> listar(String usuario, String evento) {
        return buscar(usuario, evento);
    }

    // 2) Subir ticket a S3
    @Transactional
    public Ticket subirAS3(Long id) {
        Ticket t = obtener(id);
        String nuevaKey = construirKey(t);
        if (t.getS3Key() != null && !t.getS3Key().equals(nuevaKey)) {
            s3.eliminar(t.getS3Key());
        }
        s3.subir(nuevaKey, contenidoTicket(t), "text/plain; charset=utf-8");
        t.setS3Key(nuevaKey);
        return repo.save(t);
    }

    // 3) Descargar tickets por usuario o evento (zip con los archivos desde S3)
    public byte[] descargarZip(String usuario, String evento) {
        if (vacio(usuario) && vacio(evento)) {
            throw new IllegalArgumentException("Debes indicar el parámetro 'usuario' o 'evento'");
        }
        List<Ticket> enS3 = buscar(usuario, evento).stream()
                .filter(t -> t.getS3Key() != null)
                .toList();
        if (enS3.isEmpty()) {
            throw new NoSuchElementException("No hay tickets subidos a S3 para ese filtro");
        }
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(bos)) {
            for (Ticket t : enS3) {
                byte[] archivo = s3.descargar(t.getS3Key());
                zip.putNextEntry(new ZipEntry(t.getS3Key().substring(t.getS3Key().lastIndexOf('/') + 1)));
                zip.write(archivo);
                zip.closeEntry();
            }
            zip.finish();
            return bos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Error armando el zip", e);
        }
    }

    // 4) Modificar detalles del ticket (y avisar a la cola 1)
    @Transactional
    public Ticket modificar(Long id, TicketUpdateRequest req) {
        Ticket t = obtener(id);
        if (!vacio(req.evento())) t.setEvento(req.evento().trim());
        if (!vacio(req.usuario())) t.setUsuario(req.usuario().trim());
        if (req.asiento() != null) t.setAsiento(req.asiento());
        if (req.precio() != null) t.setPrecio(req.precio());
        if (req.estado() != null) t.setEstado(req.estado());
        repo.save(t);
        // Si el ticket ya estaba en S3, se actualiza también el archivo
        Ticket resultado = (t.getS3Key() != null) ? subirAS3(id) : t;
        resultado.setColaDestino(producer.publicar(mensaje(resultado, "MODIFICADO", false)));
        return resultado;
    }

    // 5) Eliminar ticket específico (en la BD y en S3, y avisar a la cola 1)
    @Transactional
    public String eliminar(Long id) {
        Ticket t = obtener(id);
        TicketMensaje msg = mensaje(t, "ELIMINADO", false);
        if (t.getS3Key() != null) {
            s3.eliminar(t.getS3Key());
        }
        repo.delete(t);
        return producer.publicar(msg);
    }

    // 6) Estadísticas de ventas y reservas por evento
    public List<EstadisticasEvento> estadisticas(String evento) {
        List<Ticket> tickets = vacio(evento) ? repo.findAll() : repo.findByEventoIgnoreCase(evento);
        Map<String, List<Ticket>> porEvento = tickets.stream()
                .collect(Collectors.groupingBy(Ticket::getEvento, TreeMap::new, Collectors.toList()));

        List<EstadisticasEvento> resultado = new ArrayList<>();
        porEvento.forEach((nombre, lista) -> {
            long vendidos = lista.stream().filter(t -> t.getEstado() == EstadoTicket.VENDIDO).count();
            long reservados = lista.stream().filter(t -> t.getEstado() == EstadoTicket.RESERVADO).count();
            BigDecimal montoVendido = sumar(lista, EstadoTicket.VENDIDO);
            BigDecimal montoReservado = sumar(lista, EstadoTicket.RESERVADO);
            resultado.add(new EstadisticasEvento(nombre, lista.size(), reservados, vendidos, montoVendido, montoReservado));
        });
        return resultado;
    }

    // ---------- helpers ----------

    public Ticket obtener(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe el ticket con id " + id));
    }

    private TicketMensaje mensaje(Ticket t, String accion, boolean simularError) {
        return new TicketMensaje(accion, t.getId(), t.getEvento(), t.getUsuario(), t.getAsiento(),
                t.getPrecio(), t.getEstado() == null ? null : t.getEstado().name(),
                LocalDateTime.now(), simularError);
    }

    private List<Ticket> buscar(String usuario, String evento) {
        if (!vacio(usuario) && !vacio(evento)) return repo.findByUsuarioIgnoreCaseAndEventoIgnoreCase(usuario, evento);
        if (!vacio(usuario)) return repo.findByUsuarioIgnoreCase(usuario);
        if (!vacio(evento)) return repo.findByEventoIgnoreCase(evento);
        return repo.findAll();
    }

    private BigDecimal sumar(List<Ticket> lista, EstadoTicket estado) {
        return lista.stream()
                .filter(t -> t.getEstado() == estado)
                .map(Ticket::getPrecio)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** tickets/{evento}/{usuario}/ticket-{id}.txt */
    private String construirKey(Ticket t) {
        return "tickets/" + limpiar(t.getEvento()) + "/" + limpiar(t.getUsuario()) + "/ticket-" + t.getId() + ".txt";
    }

    private String limpiar(String texto) {
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase().replaceAll("[^a-z0-9@._-]+", "-");
    }

    private byte[] contenidoTicket(Ticket t) {
        String txt = """
                ==============================
                       TICKET DE EVENTO
                ==============================
                ID:        %d
                Evento:    %s
                Usuario:   %s
                Asiento:   %s
                Precio:    $%s
                Estado:    %s
                Creado:    %s
                ==============================
                """.formatted(t.getId(), t.getEvento(), t.getUsuario(),
                t.getAsiento() == null ? "-" : t.getAsiento(),
                t.getPrecio().toPlainString(), t.getEstado(), t.getFechaCreacion());
        return txt.getBytes(StandardCharsets.UTF_8);
    }

    private boolean vacio(String s) {
        return s == null || s.isBlank();
    }
}
