package com.stokai.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Objets échangés avec le frontend (JSON). */
public final class Dtos {

    private Dtos() {
    }

    // ---------- Authentification / utilisateurs ----------
    public record LoginRequest(String email, String password) {}
    public record LoginResponse(String token, UserDto user) {}
    public record UserDto(Long id, String fullName, String email, String role, Long siteId, String siteName, boolean active) {}
    public record UserForm(String fullName, String email, String password, String role, Long siteId, Boolean active) {}
    public record ProfileForm(String fullName, String email) {}
    public record PasswordForm(String current, String next) {}

    // ---------- Référentiels ----------
    public record SiteDto(Long id, String code, String name, String type, String city, int locations,
                          long references, BigDecimal stockValue) {}
    public record SiteForm(String code, String name, String type, String city, Integer locations) {}
    public record CategoryDto(Long id, String name, String description, int defaultMin, long productCount) {}
    public record CategoryForm(String name, String description, Integer defaultMin) {}
    public record SupplierDto(Long id, String name, String email, String phone, int leadTimeDays,
                              int punctuality, long orderCount) {}
    public record SupplierForm(String name, String email, String phone, Integer leadTimeDays) {}

    // ---------- Produits ----------
    public record ProductRow(Long id, String ref, String name, String category, int totalQty, BigDecimal salePrice,
                             String status, String aiHint) {}
    public record SiteStock(Long siteId, String siteName, int quantity, int minQty, boolean low) {}
    public record ProductAnalysis(double avgDaily, int growthPct, Integer daysLeft, int suggestedQty,
                                  String supplierName, String text) {}
    public record ProductDetail(Long id, String ref, String name, String description, String barcode,
                                Long categoryId, String categoryName, Long supplierId, String supplierName,
                                BigDecimal purchasePrice, BigDecimal salePrice, int minStock, boolean active,
                                List<SiteStock> sites, ProductAnalysis analysis) {}
    public record ProductForm(String ref, String name, String description, String barcode, Long categoryId,
                              Long supplierId, BigDecimal purchasePrice, BigDecimal salePrice, Integer minStock) {}

    // ---------- Stocks et mouvements ----------
    public record SiteQty(Long siteId, int quantity, boolean low) {}
    public record StockRow(Long productId, String ref, String name, List<SiteQty> perSite, int total,
                           int reserved, int available) {}
    public record SiteSummary(Long id, String name, BigDecimal value, long references) {}
    public record StockOverview(List<SiteSummary> sites, List<StockRow> rows) {}
    public record MovementDto(Long id, LocalDateTime createdAt, String type, Long productId, String productRef,
                              String productName, String siteLabel, int quantity, String userName) {}
    public record MovementForm(String type, Long productId, Long fromSiteId, Long toSiteId, Integer quantity,
                               String note) {}

    // ---------- Commandes fournisseurs ----------
    public record OrderRow(Long id, String number, String supplierName, LocalDateTime createdAt,
                           LocalDate expectedAt, BigDecimal total, String origin, String status) {}
    public record OrderKpis(long toValidate, long toReceive, long partial, long doneThisMonth) {}
    public record OrdersView(OrderKpis kpis, List<OrderRow> rows) {}
    public record OrderLineDto(Long id, Long productId, String ref, String name, int ordered, int received,
                               BigDecimal unitPrice, BigDecimal total) {}
    public record OrderDetail(Long id, String number, Long supplierId, String supplierName, Long siteId,
                              String siteName, String status, String origin, LocalDateTime createdAt,
                              LocalDate expectedAt, String validatedBy, LocalDateTime validatedAt,
                              BigDecimal total, List<OrderLineDto> lines) {}
    public record OrderLineForm(Long productId, Integer quantity, BigDecimal unitPrice) {}
    public record OrderForm(Long supplierId, Long siteId, LocalDate expectedAt, List<OrderLineForm> lines) {}
    public record ReceiveLine(Long lineId, Integer quantity) {}
    public record ReceiveForm(List<ReceiveLine> lines) {}

    // ---------- Inventaires ----------
    public record InventoryRow(Long id, String code, String siteName, String status, LocalDateTime createdAt,
                               int progress, int countedProducts, int totalProducts, int gaps) {}
    public record InventoryLineDto(Long id, Long productId, String ref, String name, int theoretical,
                                   Integer counted, Integer gap) {}
    public record InventoryDetail(Long id, String code, Long siteId, String siteName, String status,
                                  int progress, int countedProducts, int totalProducts, int gaps,
                                  String aiHint, List<InventoryLineDto> lines) {}
    public record InventoryCreate(Long siteId) {}
    public record CountLine(Long lineId, Integer counted) {}
    public record CountForm(List<CountLine> lines) {}

    // ---------- Alertes ----------
    public record AlertDto(String id, String kind, String kindLabel, String severity, String title,
                           String description, LocalDateTime at, String actionLabel, String actionRoute) {}
    public record AlertsView(int total, int threshold, int negative, int ai, List<AlertDto> items) {}

    // ---------- IA ----------
    public record Suggestion(String kind, Long productId, String ref, String name, Long siteId, String siteName,
                             Long fromSiteId, String fromSiteName, int stock, int minQty, Integer daysLeft,
                             String urgency, String urgencyLabel, String reason, int quantity, Long supplierId,
                             String supplierName, BigDecimal unitPrice, BigDecimal amount) {}
    public record ReplenishmentKpis(int count, int avoidedRuptures, BigDecimal totalAmount, int minutesSaved) {}
    public record ReplenishmentView(List<Suggestion> suggestions, ReplenishmentKpis kpis) {}
    public record ActionItem(String kind, Long productId, Long siteId, Long fromSiteId, Long supplierId,
                             Integer quantity) {}
    public record ActionForm(List<ActionItem> items, Long logId) {}
    public record ActionResult(int orders, int transfers, String message) {}
    public record ChatRequest(String message) {}
    public record StepDto(String tool, String summary) {}
    public record ChatResponse(Long logId, String question, String answer, List<StepDto> steps,
                               List<Suggestion> suggestions, boolean canPrepare, long millis, String mode,
                               LocalDateTime at) {}
    public record HistoryItem(Long logId, String question, LocalDateTime at) {}
    public record AiLogRow(Long id, LocalDateTime at, String userName, String question, String tools,
                           long durationMs, String result, String mode, String error) {}
    public record AiLogDetail(AiLogRow row, String answer, List<StepDto> steps) {}
    public record AiStats(long requestsToday, long requestsYesterday, double avgSeconds, int validatedPct,
                          int refusedPct, long errors, String errorNote) {}
    public record DecisionForm(String decision) {}
    public record SettingsDto(int historyWeeks, int safetyMarginPct, boolean llmConfigured, String llmModel) {}
    public record SettingsForm(Integer historyWeeks, Integer safetyMarginPct) {}

    // ---------- Tableau de bord ----------
    public record Kpi(String label, String value, String note) {}
    public record ChartData(List<String> labels, List<Double> stock, List<Double> stockForecast,
                            List<Double> purchases, List<Double> sales, List<Double> salesForecast) {}
    public record LowRow(String name, String site, int qty, int min, String status) {}
    public record Dashboard(List<Kpi> kpis, ChartData chart, double inMonth, double outMonth, double rotation,
                            List<Suggestion> recommendations, List<LowRow> lowRows) {}
}
