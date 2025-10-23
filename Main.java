import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Protótipo de Marketplace em Microserviços em um Único Arquivo.
 * * Este código simula a interação entre diferentes serviços (Anúncio, Pedido, Notificação)
 * usando chamadas de método diretas para comunicação síncrona (REST) e um
 * padrão de Observer (Event Bus) para comunicação assíncrona (Mensageria).
 * * Para executar:
 * 1. Salve como MarketplacePrototype.java
 * 2. Compile: javac MarketplacePrototype.java
 * 3. Execute: java MarketplacePrototype
 */
public class MarketplacePrototype {

    // --- 1. DOMAIN MODELS (Entidades do sistema, imutáveis com 'record') ---
    
    record User(UUID userId, String name) {}
    record Ad(UUID adId, String title, double price, UUID ownerId, AdStatus status) {}
    record Order(UUID orderId, UUID adId, UUID buyerId, OrderStatus status) {}

    enum AdStatus { AVAILABLE, RESERVED, SOLD }
    enum OrderStatus { CREATED, PAID, FAILED }

    // --- 2. EVENT BUS (Simulação do RabbitMQ/Kafka) ---
    
    /**
     * Interface base para todos os eventos do sistema.
     */
    interface Event { }

    /**
     * Evento disparado quando um pedido é criado e pago com sucesso.
     */
    record OrderCreatedEvent(Order order) implements Event { }

    /**
     * O EventBus gerencia a publicação e a inscrição em eventos.
     * Ele desacopla os serviços. O OrderService não conhece o NotificationService.
     */
    static class EventBus {
        private final Map<Class<? extends Event>, List<Consumer<Event>>> listeners = new HashMap<>();

        public void subscribe(Class<? extends Event> eventType, Consumer<Event> listener) {
            listeners.computeIfAbsent(eventType, k -> new ArrayList<>()).add(listener);
        }

        public void publish(Event event) {
            System.out.printf("\n[EVENT BUS] Publicando evento: %s\n", event.getClass().getSimpleName());
            List<Consumer<Event>> eventListeners = listeners.get(event.getClass());
            if (eventListeners != null) {
                for (Consumer<Event> listener : eventListeners) {
                    listener.accept(event); // Notifica cada inscrito
                }
            }
        }
    }

    // --- 3. MICROSERVICE SIMULATIONS (Classes estáticas representando cada serviço) ---
    
    /**
     * AdService: Gerencia o ciclo de vida dos anúncios.
     * Possui seu próprio "banco de dados" em memória.
     */
    static class AdService {
        private static final Map<UUID, Ad> adDatabase = new HashMap<>();

        public Ad createAd(String title, double price, User owner) {
            Ad newAd = new Ad(UUID.randomUUID(), title, price, owner.userId(), AdStatus.AVAILABLE);
            adDatabase.put(newAd.adId(), newAd);
            System.out.printf("[AdService] Anúncio criado: '%s' (ID: %s)\n", title, newAd.adId());
            return newAd;
        }

        public Ad findAdById(UUID adId) {
            return adDatabase.get(adId);
        }

        // Este método é um "event handler". Ele reage a um evento do sistema.
        public void onOrderCreated(OrderCreatedEvent event) {
            System.out.println("[AdService] Evento 'OrderCreatedEvent' recebido. Atualizando status do anúncio...");
            Ad ad = findAdById(event.order().adId());
            if (ad != null && ad.status() == AdStatus.AVAILABLE) {
                Ad updatedAd = new Ad(ad.adId(), ad.title(), ad.price(), ad.ownerId(), AdStatus.SOLD);
                adDatabase.put(ad.adId(), updatedAd);
                System.out.printf("[AdService] Status do anúncio %s alterado para VENDIDO.\n", ad.adId());
            }
        }
    }

    /**
     * PaymentService: Simula a validação de um pagamento.
     * Em um sistema real, seria uma integração complexa.
     */
    static class PaymentService {
        public boolean processPayment(UUID orderId, double amount) {
            System.out.printf("[PaymentService] Processando pagamento de R$%.2f para o pedido %s...\n", amount, orderId);
            // Simulação: Pagamento sempre aprovado.
            System.out.println("[PaymentService] Pagamento APROVADO.");
            return true;
        }
    }

    /**
     * OrderService: Orquestra a criação de um pedido.
     * Depende de outros serviços e publica eventos.
     */
    static class OrderService {
        private final EventBus eventBus;
        private final AdService adService;
        private final PaymentService paymentService;

        // Injeção de dependências
        public OrderService(EventBus eventBus, AdService adService, PaymentService paymentService) {
            this.eventBus = eventBus;
            this.adService = adService;
            this.paymentService = paymentService;
        }

        public Order createOrder(UUID adId, User buyer) {
            System.out.printf("\n[OrderService] Comprador '%s' tentando comprar o anúncio %s...\n", buyer.name(), adId);
            
            // 1. Comunicação SÍNCRONA: OrderService chama AdService diretamente.
            System.out.println("[OrderService] SYNC CALL -> Verificando status do anúncio no AdService.");
            Ad ad = adService.findAdById(adId);

            if (ad == null || ad.status() != AdStatus.AVAILABLE) {
                System.out.println("[OrderService] ERRO: Anúncio não disponível.");
                return null;
            }

            Order newOrder = new Order(UUID.randomUUID(), adId, buyer.userId(), OrderStatus.CREATED);
            
            // 2. Comunicação SÍNCRONA: OrderService chama PaymentService.
            System.out.println("[OrderService] SYNC CALL -> Solicitando pagamento ao PaymentService.");
            boolean paymentSuccess = paymentService.processPayment(newOrder.orderId(), ad.price());

            if (paymentSuccess) {
                Order paidOrder = new Order(newOrder.orderId(), adId, buyer.userId(), OrderStatus.PAID);
                
                // 3. Comunicação ASSÍNCRONA: Publica um evento informando que o pedido foi pago.
                // Outros serviços (NotificationService, AdService) vão reagir a isso.
                eventBus.publish(new OrderCreatedEvent(paidOrder));
                
                System.out.printf("[OrderService] Pedido %s criado e pago com sucesso.\n", paidOrder.orderId());
                return paidOrder;
            } else {
                return new Order(newOrder.orderId(), adId, buyer.userId(), OrderStatus.FAILED);
            }
        }
    }

    /**
     * NotificationService: Ouve eventos e notifica os usuários.
     * É completamente desacoplado do fluxo de criação de pedidos.
     */
    static class NotificationService {
        // Este método é o "event handler" que reage ao evento.
        public void onOrderCreated(OrderCreatedEvent event) {
            System.out.println("[NotificationService] Evento 'OrderCreatedEvent' recebido. Enviando notificações...");
            // Lógica para buscar os dados do comprador/vendedor e enviar email/push
            System.out.printf("[NotificationService] Notificação enviada para o comprador (ID: %s) e vendedor.\n", event.order().buyerId());
        }
    }


    // --- 4. API GATEWAY / CLIENT SIMULATION (O ponto de entrada que orquestra o fluxo) ---

    public static void main(String[] args) {
        System.out.println("=================================================");
        System.out.println("====== INICIANDO PROTÓTIPO DE MARKETPLACE ======");
        System.out.println("=================================================\n");

        // --- SETUP: Instanciando e conectando os componentes ("Injeção de Dependência") ---
        System.out.println("--- FASE DE SETUP ---");
        EventBus eventBus = new EventBus();
        
        AdService adService = new AdService();
        PaymentService paymentService = new PaymentService();
        NotificationService notificationService = new NotificationService();
        OrderService orderService = new OrderService(eventBus, adService, paymentService);

        // Inscrevendo os "listeners" no barramento de eventos.
        // O AdService precisa saber quando um pedido é criado para marcar o anúncio como vendido.
        eventBus.subscribe(OrderCreatedEvent.class, event -> adService.onOrderCreated((OrderCreatedEvent) event));
        
        // O NotificationService precisa saber para notificar os usuários.
        eventBus.subscribe(OrderCreatedEvent.class, event -> notificationService.onOrderCreated((OrderCreatedEvent) event));
        System.out.println("Serviços e Event Bus configurados.\n");
        

        // --- EXECUÇÃO: Simulando as ações de um usuário ---
        System.out.println("--- FASE DE EXECUÇÃO: SIMULANDO FLUXO DE COMPRA ---");
        
        // 1. Um vendedor cria um anúncio.
        User seller = new User(UUID.randomUUID(), "Vendedor Zé");
        Ad bookAd = adService.createAd("Livro de Arquitetura Java", 75.50, seller);
        
        // 2. Um comprador decide comprar o item. A ação dele chega ao OrderService.
        User buyer = new User(UUID.randomUUID(), "Compradora Ana");
        Order finalOrder = orderService.createOrder(bookAd.adId(), buyer);

        // 3. Verificação do estado final.
        System.out.println("\n--- FASE DE VERIFICAÇÃO ---");
        System.out.println("Fluxo síncrono finalizado. Pedido retornado: " + finalOrder);
        
        // Verificando o estado do anúncio, que foi atualizado de forma assíncrona.
        Ad finalAdState = adService.findAdById(bookAd.adId());
        System.out.println("Estado final do anúncio: " + finalAdState);
        
        System.out.println("\n=================================================");
        System.out.println("============= PROTÓTIPO FINALIZADO =============");
        System.out.println("=================================================");
    }
}