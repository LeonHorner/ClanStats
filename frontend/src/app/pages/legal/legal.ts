import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  resource,
} from '@angular/core';
import { LegalSource } from '../../core/legal';
import { DEFAULT_DESCRIPTION, PageMeta } from '../../core/page-meta';
import { isLegalDocument } from '../../core/legal-documents';
import { ErrorState } from '../../ui/error-state';
import { Missing } from '../../ui/missing';
import { Skeleton } from '../../ui/skeleton';

/**
 * Imprint, privacy policy and terms of the installation. The operator provides them as HTML;
 * Angular removes scripts and styles before showing them.
 */
@Component({
  selector: 'app-legal',
  imports: [ErrorState, Missing, Skeleton],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .legal {
      hyphens: auto;
    }
    .legal :is(h2, h3) {
      margin-top: var(--space-4);
      font-family: var(--font-display);
      font-weight: 400;
    }
    .legal p + p {
      margin-top: var(--space-2);
    }
  `,
  template: `
    @if (title(); as heading) {
      <div class="page">
        <header class="page-head">
          <h1 class="h1">{{ heading }}</h1>
        </header>
        @if (content.error()) {
          <app-error-state (retry)="content.reload()" />
        } @else if (content.isLoading()) {
          <app-skeleton [count]="6" />
        } @else if (content.value(); as html) {
          <article class="card legal" [innerHTML]="html"></article>
        } @else {
          <p class="empty" i18n="@@legal.notConfigured">
            The operator of this installation has not published this page yet.
          </p>
        }
      </div>
    } @else {
      <app-missing [title]="missingTitle" [text]="missingText" />
    }
  `,
})
export class Legal {
  /** The document from the URL: imprint, privacy or terms. */
  readonly document = input.required<string>();

  private readonly source = inject(LegalSource);

  protected readonly title = computed(() => {
    switch (this.document()) {
      case 'imprint':
        return $localize`:@@legal.imprint:Imprint`;
      case 'privacy':
        return $localize`:@@legal.privacy:Privacy policy`;
      case 'terms':
        return $localize`:@@legal.terms:Terms of use`;
      default:
        return null;
    }
  });

  protected readonly content = resource({
    params: () => {
      const name = this.document();
      return isLegalDocument(name) ? name : undefined;
    },
    loader: ({ params }) => this.source.load(params),
  });

  protected readonly missingTitle = $localize`:@@notFound.title:Page not found`;
  protected readonly missingText = $localize`:@@notFound.text:This address does not exist. Check the link or start over.`;

  constructor() {
    // Names the document in the browser tab; an unknown document is named by the missing page.
    const meta = inject(PageMeta);
    effect(() => {
      meta.navigation();
      const heading = this.title();
      if (heading !== null) {
        meta.set({ title: `${heading} · ClanStats`, description: DEFAULT_DESCRIPTION });
      }
    });
  }
}
