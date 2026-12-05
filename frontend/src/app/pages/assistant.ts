import { Component, ElementRef, ViewChild, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { ChatResponse, HistoryItem } from '../core/models';
import { FORMAT_PIPES } from '../core/format';
import { toItem } from './reappro';

interface Msg {
  q: string;
  r?: ChatResponse;
  pending?: boolean;
  error?: string;
  done?: string;
  explain?: boolean;
}

@Component({
  selector: 'app-assistant',
  imports: [FormsModule, ...FORMAT_PIPES],
  template: ` <div class="head">
      <div style="display:flex;align-items:center;gap:10px">
        <h1 class="t">Assistant IA</h1>
        <span class="ai">IA</span>
      </div>
      <span class="muted">Il propose, vous validez.</span>
    </div>
    <div class="row" style="flex-wrap:nowrap">
      <aside
        class="card hist"
        style="flex:0 0 240px;gap:10px;position:sticky;top:16px;max-height:calc(100vh - 32px);overflow:auto"
      >
        <h2 class="s" style="font-size:15px">Historique</h2>
        @for (h of history; track h.logId) {
          <button type="button" class="hb" (click)="openHistory(h)">
            <span>{{ h.question }}</span
            ><small>{{ h.at | ago }}</small>
          </button>
        }
        @if (!history.length) {
          <span class="muted">Aucune conversation.</span>
        }
      </aside>
      <section class="card" style="flex:1;min-width:0;gap:16px">
        <div #box style="display:flex;flex-direction:column;gap:16px;min-height:50vh">
          @if (!msgs.length) {
            <div style="color:#475569;font-size:14px;line-height:1.6">
              Bonjour ! Je peux analyser vos stocks, prévoir la demande et préparer des commandes.
              Essayez :
              <div style="display:flex;flex-wrap:wrap;gap:8px;margin-top:10px">
                @for (e of examples; track e) {
                  <button type="button" class="chip" (click)="ask(e)">{{ e }}</button>
                }
              </div>
            </div>
          }
          @for (m of msgs; track $index) {
            <div
              style="align-self:flex-end;max-width:80%;background:#4F46E5;color:#fff;padding:12px 16px;border-radius:16px 16px 4px 16px;font-size:14px"
            >
              {{ m.q }}
            </div>
            @if (m.pending) {
              <div class="ans" style="color:#64748B">L’assistant réfléchit…</div>
            }
            @if (m.error) {
              <div class="msg e">{{ m.error }}</div>
            }
            @if (m.r) {
              <div class="ans">
                <div style="display:flex;flex-wrap:wrap;gap:6px">
                  @for (s of m.r.steps; track $index) {
                    <span class="pill info" style="font-size:11px">⚙ {{ s.tool }}</span>
                  }
                  <span
                    class="pill"
                    [class]="m.r.mode === 'llm' ? 'pill ok' : 'pill warn'"
                    style="font-size:11px"
                    >{{
                      m.r.mode === 'llm'
                        ? 'IA Groq'
                        : m.r.mode === 'secours'
                          ? 'Secours (Groq indisponible)'
                          : 'Mode local (pas de clé)'
                    }}</span
                  >
                </div>
                <div class="md" [innerHTML]="html(m.r.answer, m.r.suggestions.length > 0)"></div>
                @if (m.r.suggestions.length) {
                  <div class="scroll">
                    <table class="tb" style="font-size:13px;min-width:420px">
                      <thead>
                        <tr>
                          <th>PRODUIT</th>
                          <th>SITE</th>
                          <th>ACTION</th>
                          <th>QTÉ</th>
                        </tr>
                      </thead>
                      <tbody>
                        @for (s of m.r.suggestions; track $index) {
                          <tr>
                            <td>
                              <strong>{{ s.name }}</strong>
                            </td>
                            <td>{{ s.siteName }}</td>
                            <td>
                              {{
                                s.kind === 'TRANSFERT'
                                  ? 'Transfert depuis ' + s.fromSiteName
                                  : 'Commande'
                              }}
                            </td>
                            <td>{{ s.quantity | num }}</td>
                          </tr>
                        }
                      </tbody>
                    </table>
                  </div>
                }
                @if (m.done) {
                  <div class="msg s">{{ m.done }}</div>
                } @else if (m.r.canPrepare) {
                  <div style="display:flex;gap:8px;flex-wrap:wrap">
                    <button type="button" class="btn sm" (click)="prepare(m)">
                      Préparer la commande</button
                    ><button type="button" class="btn o sm" (click)="refuse(m)">Refuser</button>
                  </div>
                }
                <button type="button" class="lnk" (click)="m.explain = !m.explain">
                  {{ m.explain ? 'Masquer' : 'Voir' }} l’explication
                </button>
                @if (m.explain) {
                  <ol
                    style="margin:0;padding-left:18px;font-size:13px;color:#475569;line-height:1.7"
                  >
                    <li>Question reçue.</li>
                    @for (s of m.r.steps; track $index) {
                      <li>
                        <b>{{ s.tool }}</b> : {{ s.summary }}
                      </li>
                    }
                    <li>
                      Réponse en {{ m.r.millis / 1000 | num }} s. Aucune action sans votre clic.
                    </li>
                  </ol>
                }
              </div>
            }
          }
        </div>
        <form class="bar" (ngSubmit)="send()">
          <input
            class="inp"
            name="msg"
            [(ngModel)]="text"
            placeholder="Posez votre question… (ex. Quels produits vont manquer ?)"
            autocomplete="off"
          />
          <button type="submit" class="btn" [disabled]="busy || !text.trim()">Envoyer</button>
        </form>
      </section>
    </div>`,
  styles: `
    .md {
      font-size: 14px;
      line-height: 1.65;
    }
    .md p {
      margin: 0 0 8px;
    }
    .md table {
      border-collapse: collapse;
      width: 100%;
      font-size: 13px;
      margin: 6px 0;
    }
    .md th {
      text-align: left;
      color: #64748b;
      font-size: 11px;
      font-weight: 700;
      padding: 8px;
      border-bottom: 1px solid #e6e8f2;
    }
    .md td {
      padding: 8px;
      border-bottom: 1px solid #f0f2f8;
    }
    .bar {
      display: flex;
      gap: 10px;
      position: sticky;
      bottom: 0;
      background: #fff;
      padding: 12px 0 4px;
      border-top: 1px solid #f0f2f8;
    }
    .hb {
      text-align: left;
      border: 1px solid #e6e8f2;
      background: #fff;
      border-radius: 12px;
      padding: 10px 12px;
      cursor: pointer;
      display: flex;
      flex-direction: column;
      gap: 2px;
      font-size: 13px;
      font-weight: 600;
      color: #1e1b4b;
    }
    .hb small {
      color: #64748b;
      font-weight: 400;
    }
    .hb:hover {
      background: #f4f6fb;
    }
    .chip {
      border: 1px solid #c7d2fe;
      background: #eef2ff;
      color: #4338ca;
      border-radius: 999px;
      padding: 8px 14px;
      font-size: 13px;
      font-weight: 600;
      cursor: pointer;
    }
    .ans {
      align-self: flex-start;
      max-width: 92%;
      background: #f4f6fb;
      border: 1px solid #e6e8f2;
      border-radius: 16px 16px 16px 4px;
      padding: 14px 16px;
      display: flex;
      flex-direction: column;
      gap: 10px;
      font-size: 14px;
    }
    .lnk {
      align-self: flex-start;
      border: 0;
      background: none;
      color: #4338ca;
      font-weight: 700;
      font-size: 13px;
      cursor: pointer;
      padding: 0;
    }
    @media (max-width: 900px) {
      .hist {
        display: none;
      }
    }
  `,
})
export class Assistant {
  private api = inject(ApiService);
  @ViewChild('box') box?: ElementRef<HTMLElement>;
  msgs: Msg[] = [];
  history: HistoryItem[] = [];
  text = '';
  busy = false;
  examples = [
    'Quels produits vont manquer cette semaine ?',
    'Stock de la référence A-204 à Sfax ?',
    'Prépare la commande pour les ruptures urgentes',
  ];
  constructor() {
    this.loadHistory();
  }
  /** Affiche proprement le texte du LLM : tableaux, gras, listes (le texte est d'abord échappé). */
  html(text: string, hideTables = false): string {
    const esc = (t: string) => t.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    const inline = (t: string) => esc(t).replace(/\*\*(.+?)\*\*/g, '<b>$1</b>');
    const lines = text.split('\n');
    let out = '',
      i = 0;
    while (i < lines.length) {
      const l = lines[i].trim();
      if (l.startsWith('|')) {
        const rows: string[][] = [];
        while (i < lines.length && lines[i].trim().startsWith('|')) {
          const cells = lines[i]
            .trim()
            .replace(/^\||\|$/g, '')
            .split('|')
            .map((c) => c.trim());
          if (!cells.every((c) => /^:?-{2,}:?$/.test(c))) rows.push(cells);
          i++;
        }
        if (!hideTables)
          out +=
            '<div class="scroll"><table><thead><tr>' +
            rows[0].map((c) => '<th>' + inline(c) + '</th>').join('') +
            '</tr></thead><tbody>' +
            rows
              .slice(1)
              .map((r) => '<tr>' + r.map((c) => '<td>' + inline(c) + '</td>').join('') + '</tr>')
              .join('') +
            '</tbody></table></div>';
        continue;
      }
      if (l) out += '<p>' + inline(l) + '</p>';
      i++;
    }
    return out;
  }
  async loadHistory() {
    try {
      this.history = await this.api.history();
    } catch {
      /* historique facultatif */
    }
  }
  send() {
    const t = this.text.trim();
    this.text = '';
    return this.ask(t);
  }
  async ask(q: string) {
    if (!q || this.busy) return;
    const m: Msg = { q, pending: true };
    this.msgs.push(m);
    this.busy = true;
    this.scroll();
    try {
      m.r = await this.api.chat(q);
    } catch (e) {
      m.error = errorMessage(e);
    }
    m.pending = false;
    this.busy = false;
    this.scroll();
    this.loadHistory();
  }
  async openHistory(h: HistoryItem) {
    try {
      const r = await this.api.historyItem(h.logId);
      this.msgs = [{ q: r.question, r }];
    } catch (e) {
      this.msgs = [{ q: h.question, error: errorMessage(e) }];
    }
  }
  async prepare(m: Msg) {
    try {
      const res = await this.api.validateActions(
        m.r!.suggestions.map((s) => toItem(s)),
        m.r!.logId,
      );
      m.done = res.message;
    } catch (e) {
      m.error = errorMessage(e);
    }
  }
  async refuse(m: Msg) {
    try {
      await this.api.decide(m.r!.logId, 'REFUSEE');
      m.done = 'Proposition refusée. Rien n’a été modifié.';
    } catch (e) {
      m.error = errorMessage(e);
    }
  }
  private scroll() {
    setTimeout(() => window.scrollTo({ top: document.body.scrollHeight, behavior: 'smooth' }), 50);
  }
}
