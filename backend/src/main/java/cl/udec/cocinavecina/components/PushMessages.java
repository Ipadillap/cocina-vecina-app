package cl.udec.cocinavecina.components;

import java.util.Map;
import java.util.Optional;

public final class PushMessages {
    public record Text(String title, String body) {
    }

    private static final Map<String, Text> BY_TYPE = Map.ofEntries(
        Map.entry("PROPOSAL_RECEIVED", new Text("Nueva propuesta", "Recibiste una propuesta de precio por una de tus ofertas.")),
        Map.entry("COUNTEROFFER_RECEIVED", new Text("Contraoferta recibida", "El vendedor respondió con un nuevo precio.")),
        Map.entry("REQUEST_ACCEPTED", new Text("Precio aceptado", "Aceptaron el precio de la negociación. Revisa tu pedido.")),
        Map.entry("REQUEST_REJECTED", new Text("Propuesta rechazada", "La negociación terminó porque rechazaron la propuesta.")),
        Map.entry("REQUEST_WITHDRAWN", new Text("Solicitud retirada", "El comprador retiró su solicitud.")),
        Map.entry("REQUEST_EXPIRED", new Text("Solicitud expirada", "Una solicitud expiró sin concretarse.")),
        Map.entry("ORDER_READY", new Text("Pedido listo", "Tu pedido está listo para retirar.")),
        Map.entry("DELIVERY_CODE_INVALIDATED", new Text("Código invalidado", "El código de entrega se invalidó por intentos fallidos. Genera uno nuevo.")),
        Map.entry("ORDER_DELIVERED", new Text("Pedido entregado", "El pedido fue marcado como entregado.")),
        Map.entry("ORDER_CANCELLED", new Text("Pedido cancelado", "La otra parte canceló el pedido.")),
        Map.entry("ORDER_NOT_PICKED_UP", new Text("Pedido no retirado", "Venció la ventana de retiro del pedido."))
    );

    private PushMessages() {
    }

    public static Optional<Text> of(String type) {
        return Optional.ofNullable(BY_TYPE.get(type));
    }
}
