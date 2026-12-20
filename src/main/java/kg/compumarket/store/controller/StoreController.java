package kg.compumarket.store.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpSession;
import kg.compumarket.store.model.Customer;
import kg.compumarket.store.model.Product;
import kg.compumarket.store.service.StoreService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** HTTP-контроллер: принимает запросы сайта и передаёт работу сервису. */
@RestController
@RequestMapping("/api")
public class StoreController {
    private final StoreService service;

    public StoreController(StoreService service) {
        this.service = service;
    }

    @GetMapping("/products")
    public Object products(@RequestParam(required = false) String category,
                           @RequestParam(required = false) String q) {
        return service.findProducts(category, q);
    }

    @PostMapping("/auth/register")
    public ApiResponse register(@RequestBody Customer request, HttpSession session) {
        Customer customer = service.register(request.name(), request.phone());
        session.setAttribute("phone", customer.phone());
        return new ApiResponse(customer);
    }

    @PostMapping("/auth/login")
    public ApiResponse login(@RequestBody Customer request, HttpSession session) {
        Customer customer = service.authenticate(request.name(), request.phone());
        session.setAttribute("phone", customer.phone());
        return new ApiResponse(customer);
    }

    @GetMapping("/auth/me")
    public ApiResponse currentCustomer(HttpSession session) {
        Customer customer = service.findCustomer((String) session.getAttribute("phone"));
        return new ApiResponse(customer == null ? Map.of() : customer);
    }

    @PostMapping("/auth/logout")
    public ApiResponse logout(HttpSession session) {
        session.invalidate();
        return new ApiResponse(Map.of("ok", true));
    }

    @PostMapping("/orders")
    public ApiResponse createOrder(@RequestBody CheckoutRequest request, HttpSession session) {
        Map<Long, Integer> items = new LinkedHashMap<>();
        if (request.items() != null) {
            for (OrderLineRequest line : request.items()) {
                items.merge(line.productId(), line.quantity(), Integer::sum);
            }
        }
        return new ApiResponse(service.placeOrder(items, request.address(), request.paymentMethod(),
                request.latitude(), request.longitude(), request.fulfillmentMethod(),
                (String) session.getAttribute("phone")));
    }

    @GetMapping("/orders/my")
    public Object myOrders(HttpSession session) {
        return service.customerOrders((String) session.getAttribute("phone"));
    }

    @GetMapping("/admin/stats")
    public ApiResponse adminStats(HttpSession session) {
        return new ApiResponse(service.adminStats((String) session.getAttribute("phone")));
    }

    @GetMapping("/admin/orders")
    public Object adminOrders(HttpSession session) {
        return service.adminOrders((String) session.getAttribute("phone"));
    }

    @PatchMapping("/admin/orders/{id}")
    public ApiResponse updateOrderStatus(@PathVariable long id,
                                         @RequestBody Map<String, String> request,
                                         HttpSession session) {
        service.updateOrderStatus(id, request.get("status"),
                (String) session.getAttribute("phone"));
        return new ApiResponse(Map.of("ok", true));
    }

    @GetMapping("/admin/product-images")
    public Object productImages(@RequestParam String category, HttpSession session) {
        return service.productImages(category, (String) session.getAttribute("phone"));
    }

    @GetMapping("/product-images/{category}/{filename:.+}")
    public ResponseEntity<Resource> productImage(@PathVariable String category,
                                                 @PathVariable String filename) throws java.io.IOException {
        Path image = service.productImage(category, filename);
        String type = java.nio.file.Files.probeContentType(image);
        MediaType mediaType = type == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(type);
        return ResponseEntity.ok().contentType(mediaType).body(new FileSystemResource(image));
    }

    @PostMapping("/admin/products")
    public ApiResponse createProduct(@RequestBody Product request, HttpSession session) {
        long id = service.createProduct(request, (String) session.getAttribute("phone"));
        return new ApiResponse(Map.of("id", id));
    }

    @PutMapping("/admin/products/{id}")
    public ApiResponse updateProduct(@PathVariable long id, @RequestBody Product request,
                                     HttpSession session) {
        service.updateProduct(id, request, (String) session.getAttribute("phone"));
        return new ApiResponse(Map.of("ok", true));
    }

    @DeleteMapping("/admin/products/{id}")
    public ApiResponse removeProduct(@PathVariable long id, HttpSession session) {
        service.removeProduct(id, (String) session.getAttribute("phone"));
        return new ApiResponse(Map.of("ok", true));
    }

    public record ApiResponse(Object data) { }

    public record CheckoutRequest(List<OrderLineRequest> items, String address,
                                  String paymentMethod, Double latitude, Double longitude,
                                  String fulfillmentMethod) { }

    public record OrderLineRequest(long productId, int quantity) { }
}
