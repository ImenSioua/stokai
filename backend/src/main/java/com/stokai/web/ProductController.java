package com.stokai.web;

import com.stokai.domain.Product;
import com.stokai.service.ProductService;
import com.stokai.web.Dtos.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public List<ProductRow> list(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) Long categoryId,
                                 @RequestParam(required = false) String status) {
        return service.list(q, categoryId, status);
    }

    @GetMapping("/{id}")
    public ProductDetail detail(@PathVariable Long id) {
        return service.detail(id);
    }

    @PostMapping
    public ProductDetail create(@RequestBody ProductForm form) {
        Product p = service.create(form);
        return service.detail(p.getId());
    }

    @PutMapping("/{id}")
    public ProductDetail update(@PathVariable Long id, @RequestBody ProductForm form) {
        service.update(id, form);
        return service.detail(id);
    }
}
