package cl.udec.cocinavecina.data.fake

import cl.udec.cocinavecina.data.network.AccountView
import cl.udec.cocinavecina.data.network.Cancellation
import cl.udec.cocinavecina.data.network.CocinaVecinaApi
import cl.udec.cocinavecina.data.network.CodeValidation
import cl.udec.cocinavecina.data.network.CodeView
import cl.udec.cocinavecina.data.network.Decision
import cl.udec.cocinavecina.data.network.ConsentChange
import cl.udec.cocinavecina.data.network.ConsentView
import cl.udec.cocinavecina.data.network.DeviceRegistration
import cl.udec.cocinavecina.data.network.ForgotPasswordRequest
import cl.udec.cocinavecina.data.network.RatingSummary
import cl.udec.cocinavecina.data.network.ResetPasswordRequest
import cl.udec.cocinavecina.data.network.SaleItem
import cl.udec.cocinavecina.data.network.SalesDay
import cl.udec.cocinavecina.data.network.SalesHistory
import cl.udec.cocinavecina.ui.signup.SignUpViewModel
import java.time.YearMonth
import java.time.ZoneId
import cl.udec.cocinavecina.data.network.LoginRequest
import cl.udec.cocinavecina.data.network.NearbyOffer
import cl.udec.cocinavecina.data.network.NewOffer
import cl.udec.cocinavecina.data.network.NewPickupPoint
import cl.udec.cocinavecina.data.network.NewPurchaseRequest
import cl.udec.cocinavecina.data.network.NewReport
import cl.udec.cocinavecina.data.network.OfferUnderReview
import cl.udec.cocinavecina.data.network.NewRating
import cl.udec.cocinavecina.data.network.OfferView
import cl.udec.cocinavecina.data.network.OrderView
import cl.udec.cocinavecina.data.network.PickupDetailsView
import cl.udec.cocinavecina.data.network.PickupPointView
import cl.udec.cocinavecina.data.network.Price
import cl.udec.cocinavecina.data.network.Problem
import cl.udec.cocinavecina.data.network.RefreshRequest
import cl.udec.cocinavecina.data.network.ProposalView
import cl.udec.cocinavecina.data.network.PurchaseRequestView
import cl.udec.cocinavecina.data.network.SignUpRequest
import cl.udec.cocinavecina.data.network.SignUpResponse
import cl.udec.cocinavecina.data.network.TokenResponse
import cl.udec.cocinavecina.data.network.UploadRequest
import cl.udec.cocinavecina.data.network.UploadUrl
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class FakeCocinaVecinaApi(
    private val currentToken: () -> String?,
    private val latencyMillis: Long = 400,
) : CocinaVecinaApi {
    private data class FakeRequest(val buyerId: Long, val view: PurchaseRequestView)

    private data class FakeOrder(
        private val data: OrderView,
        val code: String? = null,
        val codeAttempts: Int = 0,
        val codeIssues: Int = 0,
    ) {
        // Como el backend: el código deja de estar vigente si nunca se emitió o tras 5 intentos fallidos.
        val view: OrderView get() = data.copy(codeActive = code != null)

        fun withView(view: OrderView) = copy(data = view)
    }

    private val mutex = Mutex()
    private val users = FakeSeed.users().toMutableList()
    private val pickupPoints = FakeSeed.pickupPoints().toMutableList()
    private val offers = FakeSeed.offers(Instant.now()).toMutableList()
    private val hiddenOffers = FakeSeed.hiddenOffers(Instant.now()).toMutableList()
    private val requests = mutableListOf<FakeRequest>()
    private val orders = mutableListOf<FakeOrder>()
    private val consents = mutableMapOf<Long, MutableList<ConsentView>>()
    private val ratings = mutableMapOf(FakeSeed.SELLER_ID to mutableListOf(5, 4, 5, 5), FakeSeed.SECOND_SELLER_ID to mutableListOf(4, 5))

    init {
        val now = Instant.now()
        requests +=
            FakeRequest(
                buyerId = FakeSeed.BUYER_ID,
                view =
                    PurchaseRequestView(
                        id = 1L,
                        offerId = 1L,
                        portions = 1,
                        rounds = 0,
                        currentPrice = 4000,
                        currentParty = BUYER,
                        turn = SELLER,
                        status = "OFFER_SENT",
                        proposals = listOf(ProposalView(BUYER, 4000, now.minus(15, ChronoUnit.MINUTES).toString())),
                        buyerName = "Camila",
                    ),
            )
        requests +=
            FakeRequest(
                buyerId = FakeSeed.SECOND_BUYER_ID,
                view =
                    PurchaseRequestView(
                        id = 3L,
                        offerId = 2L,
                        portions = 1,
                        rounds = 0,
                        currentPrice = 3500,
                        currentParty = BUYER,
                        turn = SELLER,
                        status = "OFFER_SENT",
                        proposals = listOf(ProposalView(BUYER, 3500, now.minus(4, ChronoUnit.MINUTES).toString())),
                        buyerName = "Tomás",
                    ),
            )
        requests +=
            FakeRequest(
                buyerId = FakeSeed.BUYER_ID,
                view =
                    PurchaseRequestView(
                        id = 2L,
                        offerId = 6L,
                        portions = 2,
                        rounds = 1,
                        currentPrice = 3600,
                        currentParty = SELLER,
                        turn = BUYER,
                        status = "COUNTEROFFER",
                        proposals =
                            listOf(
                                ProposalView(BUYER, 3300, now.minus(10, ChronoUnit.MINUTES).toString()),
                                ProposalView(SELLER, 3600, now.minus(5, ChronoUnit.MINUTES).toString()),
                            ),
                        buyerName = "Camila",
                    ),
            )
        orders +=
            FakeOrder(
                OrderView(
                    id = 2L,
                    offerId = 2L,
                    buyerId = FakeSeed.BUYER_ID,
                    sellerId = FakeSeed.SELLER_ID,
                    agreedPrice = 3000,
                    portions = 2,
                    status = "DELIVERED",
                    acceptedAt = now.minus(40, ChronoUnit.MINUTES).toString(),
                    readyAt = now.minus(20, ChronoUnit.MINUTES).toString(),
                    deliveredAt = now.minus(5, ChronoUnit.MINUTES).toString(),
                    windowEnd = now.plus(1, ChronoUnit.HOURS).toString(),
                    buyerName = "Camila",
                ),
            )
        orders +=
            FakeOrder(
                OrderView(
                    id = 1L,
                    offerId = 2L,
                    buyerId = FakeSeed.BUYER_ID,
                    sellerId = FakeSeed.SELLER_ID,
                    agreedPrice = 3200,
                    portions = 2,
                    status = "ACCEPTED",
                    acceptedAt = now.minus(20, ChronoUnit.MINUTES).toString(),
                    windowEnd = now.plus(2, ChronoUnit.HOURS).toString(),
                    buyerName = "Camila",
                ),
                code = SEEDED_ORDER_CODE,
                codeIssues = 1,
            )
    }

    override suspend fun login(s: LoginRequest): TokenResponse =
        respond {
            val user = users.firstOrNull { it.email.equals(s.email.trim(), ignoreCase = true) && it.password == s.password }
            when {
                user == null -> fail(401, "Correo o contraseña incorrectos.")
                !user.verified -> fail(403, "Tu cuenta aún no está verificada.")
                else -> TokenResponse("$TOKEN_PREFIX${user.id}", 900, user.id, user.role, user.verified)
            }
        }

    override suspend fun register(s: SignUpRequest): SignUpResponse =
        respond {
            if (!s.adult || !s.acceptsTerms) fail(422, "Debes ser mayor de edad y aceptar los términos.")
            if (users.any { it.email.equals(s.email.trim(), ignoreCase = true) }) fail(409, "email: Ya existe una cuenta con ese correo.")
            if (s.role !in listOf(BUYER, SELLER)) fail(400, "Rol no permitido.")
            val user =
                FakeUser(
                    id = nextId(users.map { it.id }),
                    email = s.email.trim(),
                    displayName = s.displayName.trim(),
                    password = s.password,
                    role = s.role,
                    verified = true,
                    phone = s.phone,
                    termsAcceptedAt = Instant.now(),
                )
            users += user
            SignUpResponse(user.id, "Cuenta de prueba creada. En la API de prueba el correo queda verificado de inmediato.")
        }

    override suspend fun nearby(
        lat: Double,
        lon: Double,
        radius: Int,
        order: String,
    ): List<NearbyOffer> =
        respond {
            val now = Instant.now()
            val currentUserId = currentToken()?.removePrefix(TOKEN_PREFIX)?.toLongOrNull()
            val found =
                offers
                    .filter {
                        it.status == ACTIVE &&
                            it.availablePortions > 0 &&
                            it.expiresAt.isAfter(now) &&
                            (currentUserId == null || it.sellerId != currentUserId)
                    }
                    .map { offer ->
                        val point = pointOf(offer)
                        val approxLatitude = approximate(point.latitude)
                        val approxLongitude = approximate(point.longitude)
                        NearbyOffer(
                            id = offer.id,
                            title = offer.title,
                            category = offer.category,
                            basePrice = offer.basePrice,
                            minPrice = offer.minPrice,
                            availablePortions = offer.availablePortions,
                            expiresAt = offer.expiresAt.toString(),
                            approxLatitude = approxLatitude,
                            approxLongitude = approxLongitude,
                            distanceMeters = distanceMeters(lat, lon, approxLatitude, approxLongitude),
                            seller = users.first { it.id == offer.sellerId }.displayName,
                        )
                    }
                    .filter { it.distanceMeters <= radius }
            when (order) {
                "PRICE" -> found.sortedBy { it.basePrice }
                "TIME_LEFT" -> found.sortedBy { Instant.parse(it.expiresAt) }
                else -> found.sortedBy { it.distanceMeters }
            }
        }

    override suspend fun offer(id: Long): OfferView = respond { viewOf(findOffer(id)) }

    override suspend fun myPickupPoints(): List<PickupPointView> =
        respond {
            val user = requireUser()
            pickupPoints.filter { it.sellerId == user.id }.map { it.toView() }
        }

    override suspend fun createPickupPoint(p: NewPickupPoint): PickupPointView =
        respond {
            val user = requireUser()
            val point =
                FakePickupPoint(
                    id = nextId(pickupPoints.map { it.id }),
                    sellerId = user.id,
                    alias = p.alias,
                    address = p.address,
                    instructions = p.instructions,
                    latitude = p.latitude ?: CENTER_LATITUDE,
                    longitude = p.longitude ?: CENTER_LONGITUDE,
                )
            pickupPoints += point
            point.toView()
        }

    // T3: la API falsa acepta la foto sin subirla (Repository omite el PUT cuando USE_FAKE_API es true).
    override suspend fun prepareUpload(s: UploadRequest): UploadUrl =
        respond {
            requireUser()
            UploadUrl("fake-photo-${Random.nextInt(100_000, 1_000_000)}.jpg", "fake://photos", "PUT", s.contentType)
        }

    override suspend fun publish(o: NewOffer): OfferView =
        respond {
            val user = requireUser()
            if (user.role != SELLER) fail(403, "Solo las cuentas vendedoras pueden publicar.")
            if (pickupPoints.none { it.id == o.pickupPointId && it.sellerId == user.id }) fail(422, "El punto de retiro no es tuyo.")
            if (o.minPrice > o.basePrice) fail(422, "El precio mínimo no puede superar el precio base.")
            val offer =
                FakeOffer(
                    id = nextId(offers.map { it.id }),
                    sellerId = user.id,
                    pickupPointId = o.pickupPointId,
                    title = o.title,
                    description = o.description,
                    category = o.category,
                    basePrice = o.basePrice,
                    minPrice = o.minPrice,
                    availablePortions = o.portions,
                    allergens = o.allergens,
                    preparedAt = Instant.parse(o.preparedAt),
                    expiresAt = Instant.parse(o.expiresAt),
                    status = ACTIVE,
                )
            offers += offer
            viewOf(offer)
        }

    override suspend fun myOffers(): List<OfferView> =
        respond {
            val user = requireUser()
            if (user.role != SELLER) fail(403, "Solo las cuentas vendedoras tienen ofertas propias.")
            offers.filter { it.sellerId == user.id }.sortedByDescending { it.expiresAt }.map { viewOf(it) }
        }

    override suspend fun closeOffer(id: Long): Response<Unit> =
        respond {
            val offer = findOffer(id)
            if (offer.sellerId != requireUser().id) fail(403, "Esta oferta no es tuya.")
            replaceOffer(offer.copy(status = "CLOSED"))
            Response.success(Unit)
        }

    override suspend fun submit(
        offerId: Long,
        s: NewPurchaseRequest,
    ): PurchaseRequestView =
        respond {
            val user = requireUser()
            val offer = findOffer(offerId)
            if (offer.sellerId == user.id) fail(422, "No puedes comprar tu propia oferta.")
            if (offer.status != ACTIVE) fail(422, "La oferta ya no está disponible.")
            if (s.portions !in 1..offer.availablePortions) fail(422, "No quedan suficientes porciones.")
            val price = s.unitPrice ?: offer.basePrice
            if (price < offer.minPrice) fail(422, "El precio propuesto está bajo el mínimo aceptado.")
            val view =
                PurchaseRequestView(
                    id = nextId(requests.map { it.view.id }),
                    offerId = offerId,
                    portions = s.portions,
                    rounds = 0,
                    currentPrice = price,
                    currentParty = BUYER,
                    turn = SELLER,
                    status = "OFFER_SENT",
                    proposals = listOf(ProposalView(BUYER, price, Instant.now().toString())),
                    buyerName = user.displayName,
                )
            requests += FakeRequest(user.id, view)
            view
        }

    override suspend fun purchaseRequest(id: Long): PurchaseRequestView =
        respond {
            val user = requireUser()
            val request = findRequest(id)
            if (user.id != request.buyerId && user.id != findOffer(request.view.offerId).sellerId) {
                fail(403, "Esta solicitud no es tuya.")
            }
            request.view
        }

    override suspend fun myRequests(): List<PurchaseRequestView> =
        respond {
            val user = requireUser()
            requests.filter { it.buyerId == user.id }.map { it.view }
        }

    override suspend fun pendingRequests(): List<PurchaseRequestView> =
        respond {
            val user = requireUser()
            requests.filter { findOffer(it.view.offerId).sellerId == user.id && it.view.turn != null }.map { it.view }
        }

    override suspend fun counteroffer(
        id: Long,
        p: Price,
    ): PurchaseRequestView = respond { negotiate(id, SELLER, p.unitPrice, "COUNTEROFFER") }

    override suspend fun propose(
        id: Long,
        p: Price,
    ): PurchaseRequestView = respond { negotiate(id, BUYER, p.unitPrice, "OFFER_SENT") }

    override suspend fun accept(id: Long): PurchaseRequestView =
        respond {
            val request = findRequest(id)
            requireTurn(request)
            val offer = findOffer(request.view.offerId)
            if (request.view.portions > offer.availablePortions) fail(422, "No quedan suficientes porciones.")
            replaceOffer(offer.copy(availablePortions = offer.availablePortions - request.view.portions))
            val now = Instant.now()
            val order =
                OrderView(
                    id = nextId(orders.map { it.view.id }),
                    offerId = offer.id,
                    buyerId = request.buyerId,
                    sellerId = offer.sellerId,
                    agreedPrice = request.view.currentPrice,
                    portions = request.view.portions,
                    status = "ACCEPTED",
                    acceptedAt = now.toString(),
                    windowEnd = now.plus(2, ChronoUnit.HOURS).toString(),
                    buyerName = request.view.buyerName,
                )
            orders += FakeOrder(order)
            updateRequest(request) { it.copy(status = "ACCEPTED", turn = null, orderId = order.id) }
        }

    override suspend fun reject(id: Long): PurchaseRequestView =
        respond {
            val request = findRequest(id)
            requireTurn(request)
            updateRequest(request) { it.copy(status = "REJECTED", turn = null, closeReason = "REJECTED") }
        }

    override suspend fun myOrders(): List<OrderView> =
        respond {
            val user = requireUser()
            orders.map { it.view }.filter { it.buyerId == user.id || it.sellerId == user.id }
        }

    override suspend fun order(id: Long): OrderView = respond { findOrder(id).view }

    override suspend fun issueCode(id: Long): CodeView =
        respond {
            val order = findOrder(id)
            if (requireUser().id != order.view.buyerId) fail(403, "Solo quien compra puede generar el código.")
            if (order.view.status !in IN_PROGRESS_ORDER) fail(409, "El pedido ya no está en curso.")
            if (order.code == null && order.codeIssues >= MAX_CODE_ISSUES) fail(409, "Se alcanzó el máximo de códigos emitidos para este pedido")
            val code = order.code ?: Random.nextInt(100_000, 1_000_000).toString()
            val issues = if (order.code == null) order.codeIssues + 1 else order.codeIssues
            replaceOrder(order.copy(code = code, codeAttempts = 0, codeIssues = issues))
            CodeView(id, code, order.view.windowEnd)
        }

    override suspend fun markReady(id: Long): OrderView =
        respond {
            val order = findOrder(id)
            if (requireUser().id != order.view.sellerId) fail(403, "Solo quien vende puede marcar el pedido como listo.")
            if (order.view.status != "ACCEPTED") fail(422, "El pedido no se puede marcar como listo.")
            replaceOrder(order.withView(order.view.copy(status = "READY_FOR_PICKUP", readyAt = Instant.now().toString()))).view
        }

    override suspend fun validateDelivery(
        id: Long,
        v: CodeValidation,
    ): OrderView =
        respond {
            val order = findOrder(id)
            if (requireUser().id != order.view.sellerId) fail(403, "Solo quien vende puede validar la entrega.")
            if (order.view.status != "READY_FOR_PICKUP") fail(422, "Primero marca el pedido como listo para retiro.")
            if (order.code == null) fail(409, "No hay un código vigente; el comprador debe emitir uno nuevo")
            if (order.code != v.code.trim()) {
                val attempts = order.codeAttempts + 1
                if (attempts >= MAX_CODE_ATTEMPTS) {
                    replaceOrder(order.copy(code = null, codeAttempts = attempts))
                    fail(422, "Código incorrecto. Se agotaron los intentos y el código quedó invalidado")
                }
                replaceOrder(order.copy(codeAttempts = attempts))
                fail(422, "Código incorrecto. Intentos restantes: ${MAX_CODE_ATTEMPTS - attempts}")
            }
            replaceOrder(order.withView(order.view.copy(status = "DELIVERED", deliveredAt = Instant.now().toString()))).view
        }

    override suspend fun cancel(
        id: Long,
        c: Cancellation,
    ): OrderView =
        respond {
            val order = findOrder(id)
            if (order.view.status != "ACCEPTED") fail(422, "El pedido ya no se puede cancelar.")
            replaceOrder(order.withView(order.view.copy(status = "CANCELLED"))).view
        }

    override suspend fun rateOrder(
        id: Long,
        r: NewRating,
    ): Response<Unit> =
        respond {
            val order = findOrder(id)
            if (requireUser().id != order.view.buyerId) fail(403, "Solo quien compra puede calificar el pedido.")
            if (order.view.status != "DELIVERED") fail(409, "Solo puedes calificar un pedido entregado.")
            if (r.score !in 1..5) fail(422, "La calificación debe estar entre 1 y 5.")
            ratings.getOrPut(order.view.sellerId) { mutableListOf() } += r.score
            Response.success(Unit)
        }

    override suspend fun pickupDetails(id: Long): PickupDetailsView =
        respond {
            val order = findOrder(id)
            val deliveredAt = order.view.deliveredAt?.let(Instant::parse)
            val unlocked =
                order.view.status in listOf("ACCEPTED", "READY_FOR_PICKUP") ||
                    (deliveredAt != null && Instant.now().isBefore(deliveredAt.plus(1, ChronoUnit.HOURS)))
            if (!unlocked) fail(403, "Los datos de retiro ya no están disponibles.")
            val point = pointOf(findOffer(order.view.offerId))
            val seller = users.first { it.id == order.view.sellerId }
            PickupDetailsView(point.address, point.instructions, point.latitude, point.longitude, seller.phone)
        }

    override suspend fun report(
        offerId: Long,
        r: NewReport,
    ): Response<Unit> =
        respond {
            findOffer(offerId)
            Response.success(Unit)
        }

    override suspend fun moderationQueue(): List<OfferUnderReview> =
        respond {
            if (requireUser().role != MODERATOR) fail(403, "Solo moderación puede ver esta cola.")
            hiddenOffers.toList()
        }

    override suspend fun decideOffer(
        offerId: Long,
        d: Decision,
    ): Response<Unit> =
        respond {
            if (requireUser().role != MODERATOR) fail(403, "Solo moderación puede decidir.")
            val offer = findOffer(offerId)
            replaceOffer(offer.copy(status = if (d.action == "REACTIVATE") ACTIVE else "WITHDRAWN"))
            hiddenOffers.removeAll { it.offerId == offerId }
            Response.success(Unit)
        }

    override suspend fun decideAccount(
        accountId: Long,
        d: Decision,
    ): Response<Unit> =
        respond {
            if (requireUser().role != MODERATOR) fail(403, "Solo moderación puede decidir.")
            if (users.none { it.id == accountId }) fail(404, "La cuenta no existe.")
            Response.success(Unit)
        }

    override suspend fun registerDevice(r: DeviceRegistration): Response<Unit> = respond { Response.success(Unit) }

    override suspend fun unregisterDevice(pushToken: String): Response<Unit> = respond { Response.success(Unit) }

    // Token válido en la API falsa: `fake-reset-<idDeUsuario>` (no hay correo real; se abre con un enlace o adb).
    override suspend fun forgotPassword(r: ForgotPasswordRequest): Response<Unit> = respond { Response.success(Unit) }

    override suspend fun resetPassword(r: ResetPasswordRequest): Response<Unit> =
        respond {
            val id = r.token.removePrefix("fake-reset-").toLongOrNull()
            val index = users.indexOfFirst { it.id == id }
            if (!r.token.startsWith("fake-reset-") || index < 0) fail(409, "El enlace no es válido o ya venció")
            if (!SignUpViewModel.isStrongPassword(r.password)) fail(422, "password: El formato de la contraseña no es correcto.")
            users[index] = users[index].copy(password = r.password)
            Response.success(Unit)
        }

    override suspend fun myConsents(): List<ConsentView> = respond { consentsOf(requireUser()).toList() }

    override suspend fun setConsent(
        type: String,
        c: ConsentChange,
    ): ConsentView =
        respond {
            val list = consentsOf(requireUser())
            val index = list.indexOfFirst { it.type == type }
            if (index < 0) fail(400, "Tipo de consentimiento desconocido.")
            if (type == "TERMS" && !c.granted) fail(422, "Los términos son obligatorios; para retirarlos elimina tu cuenta")
            val now = Instant.now().toString()
            val updated =
                if (c.granted) list[index].copy(granted = true, grantedAt = now, revokedAt = null) else list[index].copy(granted = false, revokedAt = now)
            list[index] = updated
            updated
        }

    override suspend fun sellerHistory(month: String?): SalesHistory =
        respond {
            val user = requireUser()
            if (user.role != SELLER) fail(403, "Solo las cuentas vendedoras tienen historial.")
            val zone = ZoneId.of("America/Santiago")
            val period =
                try {
                    month?.let { YearMonth.parse(it) } ?: YearMonth.now(zone)
                } catch (e: java.time.format.DateTimeParseException) {
                    fail(400, "month: el formato es yyyy-MM, por ejemplo 2026-11")
                }
            val sales =
                orders.map { it.view }
                    .filter { it.sellerId == user.id && it.status == "DELIVERED" && it.deliveredAt != null }
                    .filter { YearMonth.from(Instant.parse(it.deliveredAt!!).atZone(zone)) == period }
                    .map { SaleItem(it.id, it.offerId, findOffer(it.offerId).title, it.agreedPrice, it.portions, it.agreedPrice.toLong() * it.portions, it.deliveredAt!!) }
            val days =
                sales.groupBy { Instant.parse(it.deliveredAt).atZone(zone).toLocalDate() }.toSortedMap()
                    .map { (day, list) -> SalesDay(day.toString(), list.size, list.sumOf { it.total }) }
            SalesHistory(period.toString(), offers.count { it.sellerId == user.id }, sales.size, sales.sumOf { it.total }, days, sales)
        }

    override suspend fun userRating(id: Long): RatingSummary =
        respond {
            if (users.none { it.id == id }) fail(404, "No existe el usuario $id")
            val scores = ratings[id].orEmpty()
            RatingSummary(id, scores.takeIf { it.isNotEmpty() }?.average(), scores.size.toLong())
        }

    override suspend fun withdraw(id: Long): PurchaseRequestView =
        respond {
            val request = findRequest(id)
            if (requireUser().id != request.buyerId) fail(403, "Solo el comprador puede retirar su solicitud")
            if (request.view.turn == null) fail(409, "La solicitud ya está cerrada (${request.view.status})")
            updateRequest(request) { it.copy(status = "CANCELLED", turn = null, closeReason = "Retirada por el comprador") }
        }

    override suspend fun logout(r: RefreshRequest): Response<Unit> = respond { Response.success(Unit) }

    override suspend fun verify(token: String): ResponseBody =
        respond {
            if (token.isBlank()) fail(409, "El enlace no es válido o ya venció")
            "Cuenta verificada.".toResponseBody("text/plain".toMediaType())
        }

    override suspend fun account(): AccountView =
        respond {
            val user = requireUser()
            AccountView(
                id = user.id,
                email = user.email,
                displayName = user.displayName,
                phone = user.phone,
                role = user.role,
                verified = user.verified,
                termsVersion = TERMS_VERSION,
                termsAcceptedAt = user.termsAcceptedAt.toString(),
            )
        }

    override suspend fun exportAccount(): ResponseBody =
        respond {
            val user = requireUser()
            exportOf(user).toString().toResponseBody(JSON_MEDIA_TYPE)
        }

    override suspend fun deleteAccount(): Response<Unit> =
        respond {
            val user = requireUser()
            val inProgress = orders.any { (it.view.buyerId == user.id || it.view.sellerId == user.id) && it.view.status in IN_PROGRESS_ORDER }
            if (inProgress) fail(409, "Tienes pedidos en curso. Entrégalos o cancélalos antes de eliminar tu cuenta.")
            offers.replaceAll { if (it.sellerId == user.id && it.status == "ACTIVE") it.copy(status = "WITHDRAWN") else it }
            pickupPoints.removeAll { it.sellerId == user.id }
            users.removeAll { it.id == user.id }
            Response.success(Unit)
        }

    private fun consentsOf(user: FakeUser): MutableList<ConsentView> =
        consents.getOrPut(user.id) {
            val since = user.termsAcceptedAt.toString()
            mutableListOf(
                ConsentView("TERMS", true, since, null, TERMS_VERSION),
                ConsentView("LOCATION", true, since, null, TERMS_VERSION),
                ConsentView("NOTIFICATIONS", false, null, null, null),
            )
        }

    private fun exportOf(user: FakeUser): JsonObject =
        buildJsonObject {
            putJsonObject("account") {
                put("id", user.id)
                put("email", user.email)
                put("displayName", user.displayName)
                put("phone", user.phone)
                put("role", user.role)
                put("verified", user.verified)
                put("termsVersion", TERMS_VERSION)
                put("termsAcceptedAt", user.termsAcceptedAt.toString())
            }
            putJsonArray("pickupPoints") {
                pickupPoints.filter { it.sellerId == user.id }.forEach { point ->
                    add(
                        buildJsonObject {
                            put("id", point.id)
                            put("alias", point.alias)
                            put("address", point.address)
                            put("instructions", point.instructions)
                        },
                    )
                }
            }
            putJsonArray("offers") {
                offers.filter { it.sellerId == user.id }.forEach { offer ->
                    add(
                        buildJsonObject {
                            put("id", offer.id)
                            put("title", offer.title)
                            put("basePrice", offer.basePrice)
                            put("status", offer.status)
                            put("expiresAt", offer.expiresAt.toString())
                        },
                    )
                }
            }
            putJsonArray("purchaseRequests") {
                requests.filter { it.buyerId == user.id }.forEach { request ->
                    add(
                        buildJsonObject {
                            put("id", request.view.id)
                            put("offerId", request.view.offerId)
                            put("portions", request.view.portions)
                            put("currentPrice", request.view.currentPrice)
                            put("status", request.view.status)
                        },
                    )
                }
            }
            putJsonArray("orders") {
                orders.filter { it.view.buyerId == user.id || it.view.sellerId == user.id }.forEach { order ->
                    add(
                        buildJsonObject {
                            put("id", order.view.id)
                            put("offerId", order.view.offerId)
                            put("agreedPrice", order.view.agreedPrice)
                            put("portions", order.view.portions)
                            put("status", order.view.status)
                            put("acceptedAt", order.view.acceptedAt)
                        },
                    )
                }
            }
            put("exportedAt", Instant.now().toString())
        }

    private suspend fun <T> respond(block: () -> T): T {
        delay(latencyMillis)
        return mutex.withLock { block() }
    }

    private fun requireUser(): FakeUser {
        val id = currentToken()?.removePrefix(TOKEN_PREFIX)?.toLongOrNull() ?: fail(401, "Inicia sesión para continuar.")
        return users.firstOrNull { it.id == id } ?: fail(401, "Tu sesión de prueba expiró. Vuelve a iniciar sesión.")
    }

    private fun requireTurn(request: FakeRequest) {
        val user = requireUser()
        val party = if (user.id == request.buyerId) BUYER else SELLER
        if (request.view.turn != party) fail(422, "No es tu turno en esta negociación.")
    }

    private fun negotiate(
        id: Long,
        party: String,
        price: Int,
        status: String,
    ): PurchaseRequestView {
        val request = findRequest(id)
        requireTurn(request)
        val offer = findOffer(request.view.offerId)
        if (price < offer.minPrice || price > offer.basePrice) fail(422, "El precio debe estar entre el mínimo y el precio base.")
        // Igual que el backend: `rounds` cuenta las contraofertas de quien vende y ninguna parte propone tras la 3.ª.
        if (request.view.rounds >= MAX_ROUNDS) fail(422, "Se alcanzó el máximo de rondas de negociación.")
        return updateRequest(request) {
            it.copy(
                rounds = if (party == SELLER) it.rounds + 1 else it.rounds,
                currentPrice = price,
                currentParty = party,
                turn = if (party == BUYER) SELLER else BUYER,
                status = status,
                proposals = it.proposals + ProposalView(party, price, Instant.now().toString()),
            )
        }
    }

    private fun findOffer(id: Long): FakeOffer = offers.firstOrNull { it.id == id } ?: fail(404, "La oferta no existe.")

    private fun findRequest(id: Long): FakeRequest = requests.firstOrNull { it.view.id == id } ?: fail(404, "La solicitud no existe.")

    private fun findOrder(id: Long): FakeOrder {
        val user = requireUser()
        val order = orders.firstOrNull { it.view.id == id } ?: fail(404, "El pedido no existe.")
        if (user.id != order.view.buyerId && user.id != order.view.sellerId) fail(403, "Este pedido no es tuyo.")
        return order
    }

    private fun pointOf(offer: FakeOffer): FakePickupPoint = pickupPoints.first { it.id == offer.pickupPointId }

    private fun replaceOffer(offer: FakeOffer) {
        offers[offers.indexOfFirst { it.id == offer.id }] = offer
    }

    private fun replaceOrder(order: FakeOrder): FakeOrder {
        orders[orders.indexOfFirst { it.view.id == order.view.id }] = order
        return order
    }

    private fun updateRequest(
        request: FakeRequest,
        change: (PurchaseRequestView) -> PurchaseRequestView,
    ): PurchaseRequestView {
        val updated = request.copy(view = change(request.view))
        requests[requests.indexOf(request)] = updated
        return updated.view
    }

    private fun viewOf(offer: FakeOffer): OfferView {
        val point = pointOf(offer)
        val seller = users.first { it.id == offer.sellerId }
        return OfferView(
            id = offer.id,
            sellerId = offer.sellerId,
            seller = seller.displayName,
            title = offer.title,
            description = offer.description,
            category = offer.category,
            basePrice = offer.basePrice,
            minPrice = offer.minPrice,
            availablePortions = offer.availablePortions,
            allergens = offer.allergens.ifEmpty { listOf("NONE_KNOWN") },
            preparedAt = offer.preparedAt.toString(),
            expiresAt = offer.expiresAt.toString(),
            status = offer.status,
            approxLatitude = approximate(point.latitude),
            approxLongitude = approximate(point.longitude),
            totalPortions = offer.totalPortions,
            sellerVerified = seller.verified,
        )
    }

    private fun FakePickupPoint.toView() = PickupPointView(id, alias, approximate(latitude), approximate(longitude))

    private fun nextId(ids: List<Long>): Long = (ids.maxOrNull() ?: 0L) + 1

    private fun approximate(value: Double): Double = Math.round(value / ZONE_DEGREES) * ZONE_DEGREES

    private fun distanceMeters(
        fromLatitude: Double,
        fromLongitude: Double,
        toLatitude: Double,
        toLongitude: Double,
    ): Long {
        val deltaLatitude = Math.toRadians(toLatitude - fromLatitude)
        val deltaLongitude = Math.toRadians(toLongitude - fromLongitude)
        val a =
            sin(deltaLatitude / 2) * sin(deltaLatitude / 2) +
                cos(Math.toRadians(fromLatitude)) * cos(Math.toRadians(toLatitude)) *
                sin(deltaLongitude / 2) * sin(deltaLongitude / 2)
        return (EARTH_RADIUS_METERS * 2 * atan2(sqrt(a), sqrt(1 - a))).roundToLong()
    }

    private fun fail(
        code: Int,
        detail: String,
    ): Nothing {
        val body = Json.encodeToString(Problem.serializer(), Problem(status = code, detail = listOf(detail)))
        throw HttpException(Response.error<Any>(code, body.toResponseBody(PROBLEM_JSON)))
    }

    private companion object {
        const val TOKEN_PREFIX = "fake-token-"
        const val SEEDED_ORDER_CODE = "482913"
        const val TERMS_VERSION = "1.0"
        val IN_PROGRESS_ORDER = listOf("ACCEPTED", "READY_FOR_PICKUP")
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
        const val BUYER = "BUYER"
        const val SELLER = "SELLER"
        const val MODERATOR = "MODERATOR"
        const val ACTIVE = "ACTIVE"
        const val MAX_ROUNDS = 3
        const val MAX_CODE_ATTEMPTS = 5
        const val MAX_CODE_ISSUES = 2
        const val CENTER_LATITUDE = -36.8270
        const val CENTER_LONGITUDE = -73.0503
        const val ZONE_DEGREES = 0.0036
        const val EARTH_RADIUS_METERS = 6_371_000.0
        val PROBLEM_JSON = "application/problem+json".toMediaType()
    }
}
