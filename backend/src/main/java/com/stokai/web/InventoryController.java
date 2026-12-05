package com.stokai.web;

import com.stokai.domain.Inventory;
import com.stokai.service.InventoryService;
import com.stokai.web.Dtos.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/inventories")
public class InventoryController {

    private final InventoryService service;
    private final CurrentUser current;

    public InventoryController(InventoryService service, CurrentUser current) {
        this.service = service;
        this.current = current;
    }

    @GetMapping
    public List<InventoryRow> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public InventoryDetail detail(@PathVariable Long id) {
        return service.detail(service.get(id));
    }

    @PostMapping
    @Transactional
    public InventoryDetail create(@RequestBody InventoryCreate form, Authentication auth) {
        Inventory inv = service.create(form.siteId(), current.get(auth));
        return service.detail(inv);
    }

    @PutMapping("/{id}/counts")
    @Transactional
    public InventoryDetail counts(@PathVariable Long id, @RequestBody CountForm form) {
        return service.detail(service.saveCounts(id, form));
    }

    @PostMapping("/{id}/validate")
    @Transactional
    public InventoryDetail validate(@PathVariable Long id, Authentication auth) {
        return service.detail(service.validate(id, current.get(auth)));
    }
}
