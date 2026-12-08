# design-patterns-spring-pedidos

API REST em **Java 21** e **Spring Boot** demonstrando a aplicação de padrões de projeto GoF (**Strategy**, **Factory Method** e **Observer**) integrados ao container de injeção de dependência e eventos do Spring.

## Padrões implementados

- **Strategy (`EstrategiaCalculoTotal`)**: encapsula regras de cálculo de valor final (`FreteFixoStrategy` e `FreteGratisStrategy`) e seleciona a implementação dinamicamente.
- **Factory Method (`FabricaNotificador`)**: resolve o canal de notificação (`EmailNotificador` ou `SmsNotificador`) a partir de beans registrados pelo Spring.
- **Observer (`ApplicationEventPublisher` + `@EventListener`)**: publica `PedidoConfirmadoEvent` ao confirmar o pedido e aciona `PedidoEventListener` de forma desacoplada.

## Exemplo de requisição

`POST /api/pedidos`

```json
{
  "codigo": "PED-001",
  "subtotal": 100.00,
  "estrategiaFrete": "FIXO",
  "canalNotificacao": "EMAIL"
}
