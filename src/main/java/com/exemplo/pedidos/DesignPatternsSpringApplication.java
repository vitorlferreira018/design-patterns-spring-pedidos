package com.exemplo.pedidos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@SpringBootApplication
public class DesignPatternsSpringApplication {

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        SpringApplication.run(DesignPatternsSpringApplication.class, args);
    }
}

// ==================== DTOs E EVENTO ====================

record CriarPedidoRequest(
        String codigo,
        BigDecimal subtotal,
        String estrategiaFrete,
        String canalNotificacao
) {}

record PedidoResponse(
        String codigo,
        BigDecimal subtotal,
        BigDecimal valorFinal,
        String estrategiaFrete,
        String canalNotificacao,
        String status
) {}

record ErroResponse(
        int status,
        String erro
) {}

record PedidoConfirmadoEvent(
        String codigo,
        BigDecimal valorFinal,
        String canalNotificacao
) {}

// ==================== 1. STRATEGY ====================

interface EstrategiaCalculoTotal {
    String chave();
    BigDecimal calcular(BigDecimal subtotal);
}

@Component
class FreteFixoStrategy implements EstrategiaCalculoTotal {
    private static final BigDecimal FRETE_FIXO = new BigDecimal("19.90");

    @Override
    public String chave() {
        return "FIXO";
    }

    @Override
    public BigDecimal calcular(BigDecimal subtotal) {
        return subtotal.add(FRETE_FIXO).setScale(2, RoundingMode.HALF_UP);
    }
}

@Component
class FreteGratisStrategy implements EstrategiaCalculoTotal {

    @Override
    public String chave() {
        return "GRATIS";
    }

    @Override
    public BigDecimal calcular(BigDecimal subtotal) {
        return subtotal.setScale(2, RoundingMode.HALF_UP);
    }
}

// ==================== 2. FACTORY METHOD ====================

interface Notificador {
    String canal();
    void enviar(String codigoPedido, BigDecimal valorFinal);
}

@Component
class EmailNotificador implements Notificador {

    @Override
    public String canal() {
        return "EMAIL";
    }

    @Override
    public void enviar(String codigoPedido, BigDecimal valorFinal) {
        System.out.printf("[E-MAIL] Pedido %s confirmado no valor de R$ %.2f.%n", codigoPedido, valorFinal);
    }
}

@Component
class SmsNotificador implements Notificador {

    @Override
    public String canal() {
        return "SMS";
    }

    @Override
    public void enviar(String codigoPedido, BigDecimal valorFinal) {
        System.out.printf("[SMS] Pedido %s confirmado no valor de R$ %.2f.%n", codigoPedido, valorFinal);
    }
}

@Component
class FabricaNotificador {
    private final Map<String, Notificador> notificadoresPorCanal = new ConcurrentHashMap<>();

    FabricaNotificador(List<Notificador> notificadores) {
        for (Notificador notificador : notificadores) {
            notificadoresPorCanal.put(notificador.canal().trim().toUpperCase(Locale.ROOT), notificador);
        }
    }

    public Notificador criar(String canal) {
        if (canal == null || canal.isBlank()) {
            throw new IllegalArgumentException("Canal de notificacao e obrigatorio.");
        }
        String chave = canal.trim().toUpperCase(Locale.ROOT);
        Notificador notificador = notificadoresPorCanal.get(chave);
        if (notificador == null) {
            throw new IllegalArgumentException("Canal de notificacao nao suportado: " + canal);
        }
        return notificador;
    }
}

// ==================== 3. OBSERVER (SPRING EVENTS) ====================

@Component
class PedidoEventListener {
    private final FabricaNotificador fabricaNotificador;

    PedidoEventListener(FabricaNotificador fabricaNotificador) {
        this.fabricaNotificador = fabricaNotificador;
    }

    @EventListener
    public void aoConfirmarPedido(PedidoConfirmadoEvent evento) {
        Notificador notificador = fabricaNotificador.criar(evento.canalNotificacao());
        notificador.enviar(evento.codigo(), evento.valorFinal());
    }
}

// ==================== SERVICE, CONTROLLER E ADVICE ====================

@Service
class PedidoService {
    private final Map<String, EstrategiaCalculoTotal> estrategiasPorChave = new ConcurrentHashMap<>();
    private final FabricaNotificador fabricaNotificador;
    private final ApplicationEventPublisher eventPublisher;

    PedidoService(
            List<EstrategiaCalculoTotal> estrategias,
            FabricaNotificador fabricaNotificador,
            ApplicationEventPublisher eventPublisher
    ) {
        for (EstrategiaCalculoTotal estrategia : estrategias) {
            estrategiasPorChave.put(estrategia.chave().trim().toUpperCase(Locale.ROOT), estrategia);
        }
        this.fabricaNotificador = fabricaNotificador;
        this.eventPublisher = eventPublisher;
    }

    public PedidoResponse processarPedido(CriarPedidoRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Requisicao de pedido nao pode ser nula.");
        }
        if (request.codigo() == null || request.codigo().isBlank()) {
            throw new IllegalArgumentException("Codigo do pedido e obrigatorio.");
        }
        if (request.subtotal() == null || request.subtotal().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Subtotal deve ser maior ou igual a zero.");
        }
        if (request.estrategiaFrete() == null || request.estrategiaFrete().isBlank()) {
            throw new IllegalArgumentException("Estrategia de frete e obrigatoria.");
        }

        String canalNormalizado = fabricaNotificador.criar(request.canalNotificacao()).canal();

        String chaveFrete = request.estrategiaFrete().trim().toUpperCase(Locale.ROOT);
        EstrategiaCalculoTotal estrategia = estrategiasPorChave.get(chaveFrete);
        if (estrategia == null) {
            throw new IllegalArgumentException("Estrategia de frete nao suportada: " + request.estrategiaFrete());
        }

        BigDecimal subtotalNormalizado = request.subtotal().setScale(2, RoundingMode.HALF_UP);
        BigDecimal valorFinal = estrategia.calcular(subtotalNormalizado);
        String codigoNormalizado = request.codigo().trim();

        eventPublisher.publishEvent(new PedidoConfirmadoEvent(codigoNormalizado, valorFinal, canalNormalizado));

        return new PedidoResponse(
                codigoNormalizado,
                subtotalNormalizado,
                valorFinal,
                chaveFrete,
                canalNormalizado,
                "CONFIRMADO"
        );
    }
}

@RestController
@RequestMapping("/api/pedidos")
class PedidoController {
    private final PedidoService pedidoService;

    PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @PostMapping
    public ResponseEntity<PedidoResponse> criar(@RequestBody CriarPedidoRequest request) {
        PedidoResponse resposta = pedidoService.processarPedido(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(resposta);
    }
}

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErroResponse> handleIllegalArgument(IllegalArgumentException ex) {
        ErroResponse erro = new ErroResponse(HttpStatus.BAD_REQUEST.value(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(erro);
    }
}
