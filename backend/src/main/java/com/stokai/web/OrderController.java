package com.stokai.web;

import com.stokai.domain.OrderOrigin;
import com.stokai.domain.OrderStatus;
import com.stokai.domain.PurchaseOrder;
import com.stokai.repo.PurchaseOrderRepository;
import com.stokai.service.OrderService;
import com.stokai.web.Dtos.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService service;
    private final PurchaseOrderRepository repo;
    private final CurrentUser current;

    public OrderController(OrderService service, PurchaseOrderRepository repo, CurrentUser current) {
        this.service = service;
        this.repo = repo;
        this.current = current;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public OrdersView list() {
        List<OrderRow> rows = new ArrayList<>();
        for (PurchaseOrder o : repo.findAllByOrderByCreatedAtDesc()) {
            rows.add(Mapper.orderRow(o));
        }
        OrderKpis kpis = new OrderKpis(repo.countByStatus(OrderStatus.A_VALIDER),
                repo.countByStatus(OrderStatus.A_RECEPTIONNER), repo.countByStatus(OrderStatus.RECEPTION_PARTIELLE),
                repo.countByStatusAndCreatedAtAfter(OrderStatus.TERMINEE, LocalDate.now().withDayOfMonth(1).atStartOfDay()));
        return new OrdersView(kpis, rows);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public OrderDetail detail(@PathVariable Long id) {
        return Mapper.orderDetail(service.get(id));
    }

    @PostMapping
    @Transactional
    public OrderDetail create(@RequestBody OrderForm form, Authentication auth) {
        return Mapper.orderDetail(service.create(form, current.get(auth), OrderOrigin.MANUELLE));
    }

    @PostMapping("/{id}/validate")
    @Transactional
    public OrderDetail validate(@PathVariable Long id, Authentication auth) {
        return Mapper.orderDetail(service.validate(id, current.get(auth)));
    }

    @PostMapping("/{id}/refuse")
    @Transactional
    public OrderDetail refuse(@PathVariable Long id, Authentication auth) {
        return Mapper.orderDetail(service.refuse(id, current.get(auth)));
    }

    @PostMapping("/{id}/receive")
    @Transactional
    public OrderDetail receive(@PathVariable Long id, @RequestBody ReceiveForm form, Authentication auth) {
        return Mapper.orderDetail(service.receive(id, form, current.get(auth)));
    }
}
