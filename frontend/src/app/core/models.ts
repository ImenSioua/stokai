// Formes des données échangées avec le backend (miroir de Dtos.java).

export type Role = 'ADMIN' | 'MAGASINIER';

export interface User { id: number; fullName: string; email: string; role: Role; siteId: number | null; siteName: string | null; active: boolean; }
export interface LoginResponse { token: string; user: User; }
export interface UserForm { fullName: string; email: string; password?: string; role: string; siteId: number | null; active?: boolean; }

export interface Site { id: number; code: string; name: string; type: string; city: string; locations: number; references: number; stockValue: number; }
export interface SiteForm { code: string; name: string; type: string; city: string; locations: number | null; }
export interface Category { id: number; name: string; description: string; defaultMin: number; productCount: number; }
export interface CategoryForm { name: string; description: string; defaultMin: number | null; }
export interface Supplier { id: number; name: string; email: string; phone: string; leadTimeDays: number; punctuality: number; orderCount: number; }
export interface SupplierForm { name: string; email: string; phone: string; leadTimeDays: number | null; }

export interface ProductRow { id: number; ref: string; name: string; category: string; totalQty: number; salePrice: number; status: 'NORMAL' | 'BAS' | 'PROCHE' | 'RUPTURE'; aiHint: string; }
export interface SiteStock { siteId: number; siteName: string; quantity: number; minQty: number; low: boolean; }
export interface ProductAnalysis { avgDaily: number; growthPct: number; daysLeft: number | null; suggestedQty: number; supplierName: string; text: string; }
export interface ProductDetail {
  id: number; ref: string; name: string; description: string; barcode: string;
  categoryId: number; categoryName: string; supplierId: number | null; supplierName: string;
  purchasePrice: number; salePrice: number; minStock: number; active: boolean;
  sites: SiteStock[]; analysis: ProductAnalysis;
}
export interface ProductForm {
  ref: string; name: string; description: string; barcode: string; categoryId: number | null;
  supplierId: number | null; purchasePrice: number | null; salePrice: number | null; minStock: number | null;
}

export interface SiteQty { siteId: number; quantity: number; low: boolean; }
export interface StockRow { productId: number; ref: string; name: string; perSite: SiteQty[]; total: number; reserved: number; available: number; }
export interface SiteSummary { id: number; name: string; value: number; references: number; }
export interface StockOverview { sites: SiteSummary[]; rows: StockRow[]; }
export interface Movement { id: number; createdAt: string; type: 'ENTREE' | 'SORTIE' | 'TRANSFERT' | 'AJUSTEMENT'; productId: number; productRef: string; productName: string; siteLabel: string; quantity: number; userName: string; }
export interface MovementForm { type: string; productId: number | null; fromSiteId: number | null; toSiteId: number | null; quantity: number | null; note: string; }

export type OrderStatus = 'A_VALIDER' | 'A_RECEPTIONNER' | 'RECEPTION_PARTIELLE' | 'TERMINEE' | 'REFUSEE';
export interface OrderRow { id: number; number: string; supplierName: string; createdAt: string; expectedAt: string | null; total: number; origin: 'MANUELLE' | 'IA'; status: OrderStatus; }
export interface OrderKpis { toValidate: number; toReceive: number; partial: number; doneThisMonth: number; }
export interface OrdersView { kpis: OrderKpis; rows: OrderRow[]; }
export interface OrderLine { id: number; productId: number; ref: string; name: string; ordered: number; received: number; unitPrice: number; total: number; }
export interface OrderDetail {
  id: number; number: string; supplierId: number; supplierName: string; siteId: number | null; siteName: string | null;
  status: OrderStatus; origin: 'MANUELLE' | 'IA'; createdAt: string; expectedAt: string | null;
  validatedBy: string | null; validatedAt: string | null; total: number; lines: OrderLine[];
}
export interface OrderLineForm { productId: number; quantity: number; unitPrice: number | null; }
export interface OrderForm { supplierId: number | null; siteId: number | null; expectedAt: string | null; lines: OrderLineForm[]; }

export interface InventoryRow { id: number; code: string; siteName: string; status: 'EN_COURS' | 'TERMINE'; createdAt: string; progress: number; countedProducts: number; totalProducts: number; gaps: number; }
export interface InventoryLine { id: number; productId: number; ref: string; name: string; theoretical: number; counted: number | null; gap: number | null; }
export interface InventoryDetail { id: number; code: string; siteId: number; siteName: string; status: 'EN_COURS' | 'TERMINE'; progress: number; countedProducts: number; totalProducts: number; gaps: number; aiHint: string; lines: InventoryLine[]; }

export type AlertKind = 'SEUIL' | 'NEGATIF' | 'IA_ANOMALIE' | 'IA_RUPTURE';
export interface Alert { id: string; kind: AlertKind; kindLabel: string; severity: 'RED' | 'AMBER' | 'INDIGO'; title: string; description: string; at: string; actionLabel: string; actionRoute: string; }
export interface AlertsView { total: number; threshold: number; negative: number; ai: number; items: Alert[]; }

export interface Suggestion {
  kind: 'COMMANDE' | 'TRANSFERT'; productId: number; ref: string; name: string; siteId: number; siteName: string;
  fromSiteId: number | null; fromSiteName: string | null; stock: number; minQty: number; daysLeft: number | null;
  urgency: 'URGENT' | 'BIENTOT'; urgencyLabel: string; reason: string; quantity: number;
  supplierId: number | null; supplierName: string | null; unitPrice: number | null; amount: number | null;
}
export interface ReplenishmentView { suggestions: Suggestion[]; kpis: { count: number; avoidedRuptures: number; totalAmount: number; minutesSaved: number }; }
export interface ActionItem { kind: string; productId: number; siteId: number | null; fromSiteId: number | null; supplierId: number | null; quantity: number; }
export interface ActionResult { orders: number; transfers: number; message: string; }
export interface Step { tool: string; summary: string; }
export interface ChatResponse { logId: number; question: string; answer: string; steps: Step[]; suggestions: Suggestion[]; canPrepare: boolean; millis: number; mode: string; at: string; }
export interface HistoryItem { logId: number; question: string; at: string; }
export interface AiLogRow { id: number; at: string; userName: string; question: string; tools: string; durationMs: number; result: 'VALIDEE' | 'EN_ATTENTE' | 'REFUSEE' | 'REPONSE_SEULE'; mode: string; error: string | null; }
export interface AiLogDetail { row: AiLogRow; answer: string | null; steps: Step[]; }
export interface AiStats { requestsToday: number; requestsYesterday: number; avgSeconds: number; validatedPct: number; refusedPct: number; errors: number; errorNote: string; }
export interface Settings { historyWeeks: number; safetyMarginPct: number; llmConfigured: boolean; llmModel: string; }

export interface Kpi { label: string; value: string; note: string; }
export interface ChartData { labels: string[]; stock: (number | null)[]; stockForecast: (number | null)[]; purchases: (number | null)[]; sales: (number | null)[]; salesForecast: (number | null)[]; }
export interface LowRow { name: string; site: string; qty: number; min: number; status: string; }
export interface Dashboard { kpis: Kpi[]; chart: ChartData; inMonth: number; outMonth: number; rotation: number; recommendations: Suggestion[]; lowRows: LowRow[]; }
