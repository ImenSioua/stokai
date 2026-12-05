package com.stokai.web;

import com.stokai.service.AlertService;
import com.stokai.service.DashboardService;
import com.stokai.web.Dtos.AlertsView;
import com.stokai.web.Dtos.Dashboard;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final DashboardService dashboard;
    private final AlertService alerts;

    public DashboardController(DashboardService dashboard, AlertService alerts) {
        this.dashboard = dashboard;
        this.alerts = alerts;
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard() {
        return dashboard.build();
    }

    @GetMapping("/alerts")
    public AlertsView alerts() {
        return alerts.view();
    }
}
