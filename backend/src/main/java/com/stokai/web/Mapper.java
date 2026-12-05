package com.stokai.web;

import com.stokai.domain.*;
import com.stokai.web.Dtos.*;

import java.util.ArrayList;
import java.util.List;

/** Transforme les entités JPA en objets JSON (on n'expose jamais les entités directement). */
public final class Mapper {

    private Mapper() {
    }

    public static UserDto user(AppUser u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole().name(),
                u.getSite() == null ? null : u.getSite().getId(),
                u.getSite() == null ? null : u.getSite().getName(), u.isActive());
    }

    public static MovementDto movement(StockMovement m) {
        String label;
        if (m.getType() == MovementType.TRANSFERT) {
            label = name(m.getFromSite()) + " → " + name(m.getToSite());
        } else if (m.getType() == MovementType.SORTIE) {
            label = name(m.getFromSite());
        } else {
            label = name(m.getToSite());
        }
        return new MovementDto(m.getId(), m.getCreatedAt(), m.getType().name(), m.getProduct().getId(),
                m.getProduct().getRef(), m.getProduct().getName(), label, m.getQuantity(),
                m.getUser() == null ? "—" : m.getUser().getFullName());
    }

    public static OrderRow orderRow(PurchaseOrder o) {
        return new OrderRow(o.getId(), o.number(), o.getSupplier().getName(), o.getCreatedAt(), o.getExpectedAt(),
                o.total(), o.getOrigin().name(), o.getStatus().name());
    }

    public static OrderDetail orderDetail(PurchaseOrder o) {
        List<OrderLineDto> lines = new ArrayList<>();
        for (OrderLine l : o.getLines()) {
            lines.add(new OrderLineDto(l.getId(), l.getProduct().getId(), l.getProduct().getRef(),
                    l.getProduct().getName(), l.getQuantity(), l.getReceived(), l.getUnitPrice(), l.total()));
        }
        return new OrderDetail(o.getId(), o.number(), o.getSupplier().getId(), o.getSupplier().getName(),
                o.getDeliverySite() == null ? null : o.getDeliverySite().getId(),
                o.getDeliverySite() == null ? null : o.getDeliverySite().getName(), o.getStatus().name(),
                o.getOrigin().name(), o.getCreatedAt(), o.getExpectedAt(),
                o.getValidatedBy() == null ? null : o.getValidatedBy().getFullName(), o.getValidatedAt(),
                o.total(), lines);
    }

    private static String name(Site s) {
        return s == null ? "—" : s.getName();
    }
}
