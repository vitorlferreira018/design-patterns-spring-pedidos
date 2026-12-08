package com.exemplo.pedidos;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class DesignPatternsSpringApplicationTests {

    @Autowired
    private PedidoService pedidoService;

    @Test
    void deveCalcularPedidoComFreteFixo() {
        CriarPedidoRequest request = new CriarPedidoRequest(
                "PED-001",
                new BigDecimal("100.00"),
                "FIXO",
                "EMAIL"
        );

        PedidoResponse response = pedidoService.processarPedido(request);

        assertEquals("PED-001", response.codigo());
        assertEquals(new BigDecimal("119.90"), response.valorFinal());
        assertEquals("CONFIRMADO", response.status());
    }

    @Test
    void deveCalcularPedidoComFreteGratis() {
        CriarPedidoRequest request = new CriarPedidoRequest(
                "PED-002",
                new BigDecimal("250.00"),
                "GRATIS",
                "SMS"
        );

        PedidoResponse response = pedidoService.processarPedido(request);

        assertEquals(new BigDecimal("250.00"), response.valorFinal());
        assertEquals("SMS", response.canalNotificacao());
    }

    @Test
    void deveLancarExcecaoParaEstrategiaInvalida() {
        CriarPedidoRequest request = new CriarPedidoRequest(
                "PED-003",
                new BigDecimal("80.00"),
                "INEXISTENTE",
                "EMAIL"
        );

        assertThrows(IllegalArgumentException.class, () -> pedidoService.processarPedido(request));
    }
}
