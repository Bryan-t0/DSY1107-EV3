import { Component, Input, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Subscription, timer, forkJoin, of } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';

interface Metrics { totalEventos: number; pedidosObservados: number; eventosUltimoMinuto: number; eventosPorTipo: Record<string, number>; calculadoEn: string; }
interface AuditEvent { eventId: string; pedidoId: number; tipo: string; estado: string; actor: string; occurredAt: string; }
interface AuditPage { content: AuditEvent[]; totalElements: number; }

@Component({
  selector: 'app-analytics', standalone: true, imports: [CommonModule, FormsModule],
  template: `
  <section class="analytics">
    <header><div><p>SEGUIMIENTO EN VIVO</p><h2>Métricas y auditoría</h2></div><span>Actualización cada 5 segundos</span></header>
    <p *ngIf="error()" role="alert">{{ error() }}</p>
    <div class="cards" *ngIf="metrics() as m">
      <article><strong>{{ m.totalEventos }}</strong><span>Eventos procesados</span></article>
      <article><strong>{{ m.pedidosObservados }}</strong><span>Pedidos observados</span></article>
      <article><strong>{{ m.eventosUltimoMinuto }}</strong><span>Eventos del último minuto</span></article>
    </div>
    <p *ngIf="metrics() as m">Calculado: {{ m.calculadoEn | date:'mediumTime' }}. Los datos pueden tardar unos segundos en aparecer.</p>
    <div class="types" *ngIf="metrics() as m"><span *ngFor="let entry of m.eventosPorTipo | keyvalue">{{ entry.key }}: <b>{{ entry.value }}</b></span></div>
    <h3>Historial de acciones</h3>
    <label>Filtrar por pedido <input type="number" min="1" [(ngModel)]="pedidoId" (ngModelChange)="page=0" placeholder="Todos"></label>
    <div class="table-wrap"><table><thead><tr><th>Fecha</th><th>Pedido</th><th>Acción</th><th>Estado</th><th>Usuario</th></tr></thead>
      <tbody><tr *ngFor="let event of events()"><td>{{ event.occurredAt | date:'short' }}</td><td>#{{ event.pedidoId }}</td><td>{{ event.tipo }}</td><td>{{ event.estado }}</td><td>{{ event.actor }}</td></tr></tbody>
    </table></div>
    <p *ngIf="!events().length">No hay eventos en esta página.</p>
    <footer><button type="button" (click)="page=page-1" [disabled]="page===0">Anterior</button><span>Página {{page+1}} · {{ total() }} registros</span><button type="button" (click)="page=page+1" [disabled]="(page+1)*10>=total()">Siguiente</button></footer>
  </section>`,
  styles: [`
    .analytics{margin-top:28px;padding:24px;background:#fff;border:1px solid #dbe4ee;border-radius:16px;color:#172b4d}
    header,footer{display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap}header p{font-size:12px;letter-spacing:2px;color:#296b85}h2{margin:0 0 20px}
    .cards{display:grid;grid-template-columns:repeat(3,1fr);gap:16px}article{padding:20px;background:#eff6fa;border-radius:12px}strong{display:block;font-size:34px}article span{font-size:14px}
    .types{display:flex;flex-wrap:wrap;gap:12px;margin:16px 0}.types span{padding:8px;background:#f3f6fa;border-radius:6px;font-size:12px}
    input{padding:8px;margin:8px;border:1px solid #b4c4d4;border-radius:6px;width:120px}.table-wrap{overflow-x:auto}table{width:100%;border-collapse:collapse;margin:16px 0}td,th{text-align:left;padding:12px;border-bottom:1px solid #e4eaf0;font-size:13px}button{padding:8px 16px;cursor:pointer}button:disabled{cursor:default;opacity:.5}@media(max-width:650px){.cards{grid-template-columns:1fr}}
  `]
})
export class AnalyticsComponent implements OnInit, OnDestroy {
  @Input() reportingUrl = ''; @Input() auditUrl = ''; @Input() token = '';
  private http = inject(HttpClient); private subscription?: Subscription;
  metrics = signal<Metrics | null>(null); events = signal<AuditEvent[]>([]); total = signal(0); error = signal('');
  pedidoId: number | null = null; page = 0;
  ngOnInit(): void {
    this.subscription = timer(0, 5000).pipe(switchMap(() => {
      const options = {headers: this.token ? new HttpHeaders({Authorization: `Bearer ${this.token}`}) : new HttpHeaders()};
      const filter = this.pedidoId ? `&pedidoId=${encodeURIComponent(this.pedidoId)}` : '';
      return forkJoin({
        metrics: this.http.get<Metrics>(`${this.reportingUrl}/reportes/metricas`, options).pipe(catchError(() => of(null))),
        audit: this.http.get<AuditPage>(`${this.auditUrl}/auditoria/eventos?page=${this.page}&size=10${filter}`, options).pipe(catchError(() => of(null)))
      });
    })).subscribe(result => {
      this.metrics.set(result.metrics); this.events.set(result.audit?.content ?? []); this.total.set(result.audit?.totalElements ?? 0);
      this.error.set(!result.metrics || !result.audit ? 'No se pudo actualizar uno de los servicios. Comprueba su disponibilidad y tus permisos.' : '');
    });
  }
  ngOnDestroy(): void { this.subscription?.unsubscribe(); }
}
