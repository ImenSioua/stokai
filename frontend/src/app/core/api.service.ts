import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';
import * as M from './models';

/** Tous les appels au backend Spring Boot (un seul endroit pour les URL). */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private http = inject(HttpClient);
  private base = environment.apiUrl;

  private get<T>(url: string, params?: Record<string, string | number | null | undefined>) {
    let p = new HttpParams();
    for (const [k, v] of Object.entries(params ?? {})) {
      if (v !== null && v !== undefined && v !== '') p = p.set(k, String(v));
    }
    return firstValueFrom(this.http.get<T>(this.base + url, { params: p }));
  }
  private post<T>(url: string, body: unknown = {}) { return firstValueFrom(this.http.post<T>(this.base + url, body)); }
  private put<T>(url: string, body: unknown = {}) { return firstValueFrom(this.http.put<T>(this.base + url, body)); }

  // Authentification
  login(email: string, password: string) { return this.post<M.LoginResponse>('/auth/login', { email, password }); }
  me() { return this.get<M.User>('/auth/me'); }
  saveProfile(fullName: string, email: string) { return this.put<M.User>('/auth/profile', { fullName, email }); }
  changePassword(current: string, next: string) { return this.put<{ message: string }>('/auth/password', { current, next }); }

  // Tableau de bord, alertes
  dashboard() { return this.get<M.Dashboard>('/dashboard'); }
  alerts() { return this.get<M.AlertsView>('/alerts'); }

  // Référentiels
  sites() { return this.get<M.Site[]>('/sites'); }
  saveSite(id: number | null, f: M.SiteForm) { return id ? this.put<M.Site>('/sites/' + id, f) : this.post<M.Site>('/sites', f); }
  categories() { return this.get<M.Category[]>('/categories'); }
  saveCategory(id: number | null, f: M.CategoryForm) { return id ? this.put<M.Category>('/categories/' + id, f) : this.post<M.Category>('/categories', f); }
  suppliers() { return this.get<M.Supplier[]>('/suppliers'); }
  saveSupplier(id: number | null, f: M.SupplierForm) { return id ? this.put<M.Supplier>('/suppliers/' + id, f) : this.post<M.Supplier>('/suppliers', f); }
  users() { return this.get<M.User[]>('/users'); }
  saveUser(id: number | null, f: M.UserForm) { return id ? this.put<M.User>('/users/' + id, f) : this.post<M.User>('/users', f); }

  // Produits
  products(q?: string, categoryId?: number | null, status?: string) { return this.get<M.ProductRow[]>('/products', { q, categoryId, status }); }
  product(id: number) { return this.get<M.ProductDetail>('/products/' + id); }
  saveProduct(id: number | null, f: M.ProductForm) { return id ? this.put<M.ProductDetail>('/products/' + id, f) : this.post<M.ProductDetail>('/products', f); }

  // Stocks et mouvements
  stocks() { return this.get<M.StockOverview>('/stocks'); }
  movements() { return this.get<M.Movement[]>('/movements'); }
  recordMovement(f: M.MovementForm) { return this.post<M.Movement>('/movements', f); }

  // Commandes
  orders() { return this.get<M.OrdersView>('/orders'); }
  order(id: number) { return this.get<M.OrderDetail>('/orders/' + id); }
  createOrder(f: M.OrderForm) { return this.post<M.OrderDetail>('/orders', f); }
  validateOrder(id: number) { return this.post<M.OrderDetail>(`/orders/${id}/validate`); }
  refuseOrder(id: number) { return this.post<M.OrderDetail>(`/orders/${id}/refuse`); }
  receiveOrder(id: number, lines: { lineId: number; quantity: number }[]) { return this.post<M.OrderDetail>(`/orders/${id}/receive`, { lines }); }

  // Inventaires
  inventories() { return this.get<M.InventoryRow[]>('/inventories'); }
  inventory(id: number) { return this.get<M.InventoryDetail>('/inventories/' + id); }
  createInventory(siteId: number) { return this.post<M.InventoryDetail>('/inventories', { siteId }); }
  saveCounts(id: number, lines: { lineId: number; counted: number | null }[]) { return this.put<M.InventoryDetail>(`/inventories/${id}/counts`, { lines }); }
  validateInventory(id: number) { return this.post<M.InventoryDetail>(`/inventories/${id}/validate`); }

  // IA
  replenishment() { return this.get<M.ReplenishmentView>('/ai/replenishment'); }
  validateActions(items: M.ActionItem[], logId?: number | null) { return this.post<M.ActionResult>('/ai/replenishment/validate', { items, logId: logId ?? null }); }
  ignoreActions(items: M.ActionItem[], logId?: number | null) { return this.post<M.ActionResult>('/ai/replenishment/ignore', { items, logId: logId ?? null }); }
  chat(message: string) { return this.post<M.ChatResponse>('/ai/chat', { message }); }
  history() { return this.get<M.HistoryItem[]>('/ai/history'); }
  historyItem(id: number) { return this.get<M.ChatResponse>('/ai/history/' + id); }
  decide(logId: number, decision: 'VALIDEE' | 'REFUSEE') { return this.post<M.ActionResult>('/ai/decisions/' + logId, { decision }); }
  aiLogs() { return this.get<M.AiLogRow[]>('/ai/logs'); }
  aiLog(id: number) { return this.get<M.AiLogDetail>('/ai/logs/' + id); }
  aiStats() { return this.get<M.AiStats>('/ai/stats'); }
  settings() { return this.get<M.Settings>('/ai/settings'); }
  saveSettings(historyWeeks: number, safetyMarginPct: number) { return this.put<M.Settings>('/ai/settings', { historyWeeks, safetyMarginPct }); }
}

/** Transforme une erreur HTTP en message lisible pour l'utilisateur. */
export function errorMessage(e: unknown): string {
  const err = e as { status?: number; error?: { message?: string } };
  if (err?.status === 0) return 'Le serveur ne répond pas. Vérifiez que le backend (Spring Boot) est démarré.';
  if (err?.error?.message) return err.error.message;
  if (err?.status === 403) return "Vous n'avez pas le droit de faire cette action.";
  return 'Une erreur est survenue.';
}
