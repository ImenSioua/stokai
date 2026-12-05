import { Component, inject } from '@angular/core';
import { ApiService, errorMessage } from '../core/api.service';
import { AiLogDetail, AiLogRow, AiStats } from '../core/models';
import { FORMAT_PIPES } from '../core/format';

@Component({
  selector: 'app-supervision',
  imports: [...FORMAT_PIPES],
  template: ` <div class="head">
      <h1 class="t">Supervision de l’agent IA</h1>
      <span class="muted">Chaque décision de l’IA est tracée</span>
    </div>
    @if (error) {
      <div class="msg e">{{ error }}</div>
    }
    @if (stats) {
      <section class="kpis">
        <div class="kpi">
          <span>Requêtes aujourd’hui</span><b style="color:#4338CA">{{ stats.requestsToday }}</b
          ><span class="muted">Hier : {{ stats.requestsYesterday }}</span>
        </div>
        <div class="kpi">
          <span>Temps de réponse moyen</span
          ><b style="color:#0F766E">{{ stats.avgSeconds | num }} s</b
          ><span class="muted">objectif : moins de 3 s</span>
        </div>
        <div class="kpi">
          <span>Actions validées</span><b style="color:#0F766E">{{ stats.validatedPct | num }} %</b
          ><span class="muted">{{ stats.refusedPct | num }} % refusées par l’humain</span>
        </div>
        <div class="kpi">
          <span>Erreurs</span><b style="color:#B45309">{{ stats.errors }}</b
          ><span class="muted">{{ stats.errorNote }}</span>
        </div>
      </section>
    }
    <section class="row">
      <div class="card" style="flex:2 1 520px;min-width:0">
        <h2 class="s">Journal des décisions</h2>
        <div class="scroll">
          <table class="tb" style="min-width:640px;font-size:13px">
            <thead>
              <tr>
                <th>HEURE</th>
                <th>UTILISATEUR</th>
                <th>DEMANDE</th>
                <th>OUTILS UTILISÉS</th>
                <th>DURÉE</th>
                <th>RÉSULTAT</th>
              </tr>
            </thead>
            <tbody>
              @for (l of logs; track l.id) {
                <tr
                  style="cursor:pointer"
                  [style.background]="sel?.row?.id === l.id ? '#F4F6FB' : ''"
                  (click)="select(l)"
                >
                  <td style="color:#475569">{{ l.at | daytime }}</td>
                  <td style="color:#475569">{{ l.userName }}</td>
                  <td style="font-weight:600">{{ l.question }}</td>
                  <td style="color:#475569">{{ l.tools || '—' }}</td>
                  <td>{{ l.durationMs / 1000 | num }} s</td>
                  <td>
                    <span [class]="'pill ' + tone(l.result)">{{ label(l.result) }}</span>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>
      <div class="card" style="flex:1 1 300px;min-width:0;gap:16px">
        <h2 class="s">Détail d’une décision</h2>
        @if (sel?.row?.error) {
          <div class="msg e">Erreur : {{ sel!.row.error }}</div>
        }
        @if (sel) {
          <div style="display:flex;flex-direction:column">
            <ng-container>
              <div class="st">
                <div class="dc">
                  <span class="dot" style="background:#4F46E5"></span><span class="ln"></span>
                </div>
                <div class="tx">
                  <b>1 · Question reçue</b><span>« {{ sel.row.question }} »</span>
                </div>
              </div>
              @for (s of sel.steps; track $index) {
                <div class="st">
                  <div class="dc">
                    <span class="dot" style="background:#14B8A6"></span><span class="ln"></span>
                  </div>
                  <div class="tx">
                    <b>{{ $index + 2 }} · Outil : {{ s.tool }}</b
                    ><span>{{ s.summary }}</span>
                  </div>
                </div>
              }
              <div class="st">
                <div class="dc">
                  <span class="dot" style="background:#F59E0B"></span><span class="ln"></span>
                </div>
                <div class="tx">
                  <b>Réponse ({{ sel.row.mode }})</b
                  ><span>{{ sel.answer || 'Aucune réponse enregistrée.' }}</span>
                </div>
              </div>
              <div class="st">
                <div class="dc"><span class="dot" style="background:#4F46E5"></span></div>
                <div class="tx">
                  <b>{{ label(sel.row.result) }}</b><span
                    >Aucune action sans validation humaine.</span
                  >
                </div>
              </div>
            </ng-container>
          </div>
        } @else {
          <span class="muted">Cliquez sur une ligne du journal pour voir le détail.</span>
        }
      </div>
    </section>`,
  styles: `
    .st {
      display: flex;
      gap: 12px;
    }
    .dc {
      display: flex;
      flex-direction: column;
      align-items: center;
    }
    .dot {
      width: 12px;
      height: 12px;
      border-radius: 50%;
      margin-top: 4px;
    }
    .ln {
      flex: 1;
      width: 2px;
      background: #e6e8f2;
    }
    .tx {
      padding-bottom: 18px;
      display: flex;
      flex-direction: column;
      gap: 2px;
    }
    .tx b {
      font-size: 13px;
    }
    .tx span {
      font-size: 12px;
      line-height: 1.5;
      color: #475569;
      white-space: pre-line;
    }
  `,
})
export class Supervision {
  private api = inject(ApiService);
  logs: AiLogRow[] = [];
  stats: AiStats | null = null;
  sel: AiLogDetail | null = null;
  error = '';
  constructor() {
    this.load();
  }
  async load() {
    try {
      [this.logs, this.stats] = await Promise.all([this.api.aiLogs(), this.api.aiStats()]);
      if (this.logs.length) await this.select(this.logs[0]);
    } catch (e) {
      this.error = errorMessage(e);
    }
  }
  async select(l: AiLogRow) {
    try {
      this.sel = await this.api.aiLog(l.id);
    } catch (e) {
      this.error = errorMessage(e);
    }
  }
  label(r: string) {
    return (
      (
        {
          VALIDEE: 'Validée',
          EN_ATTENTE: 'En attente',
          REFUSEE: 'Refusée',
          REPONSE_SEULE: 'Réponse seule',
        } as Record<string, string>
      )[r] ?? r
    );
  }
  tone(r: string) {
    return (
      (
        { VALIDEE: 'ok', EN_ATTENTE: 'warn', REFUSEE: 'bad', REPONSE_SEULE: 'ok' } as Record<
          string,
          string
        >
      )[r] ?? 'info'
    );
  }
}
