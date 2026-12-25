import {
  DOCUMENT,
  DestroyRef,
  Directive,
  ElementRef,
  Injectable,
  afterNextRender,
  inject,
  signal,
} from '@angular/core';

/** Height of the top bar on phones, below which a name counts as covered; also used in index.html. */
const BAR_HEIGHT = '60px';

/** Lets the top bar of the start page show the product name once the page no longer does. */
@Injectable({ providedIn: 'root' })
export class TopBar {
  /**
   * Whether the large name of the page is scrolled away. After a switch of the language it can be
   * from the start, which index.html marks on the root element.
   */
  readonly nameGone = signal(inject(DOCUMENT).documentElement.hasAttribute('data-name-gone'));
}

/** Marks the large product name of a page, which the top bar replaces when it scrolls away. */
@Directive({ selector: '[appProductName]' })
export class ProductName {
  private readonly element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly topBar = inject(TopBar);

  constructor() {
    const destroyed = inject(DestroyRef);
    afterNextRender(() => {
      const observer = new IntersectionObserver(
        (entries) => {
          this.topBar.nameGone.set(!entries[entries.length - 1].isIntersecting);
        },
        { rootMargin: `-${BAR_HEIGHT} 0px 0px 0px` },
      );
      observer.observe(this.element);
      destroyed.onDestroy(() => {
        observer.disconnect();
        this.topBar.nameGone.set(false);
      });
    });
  }
}
