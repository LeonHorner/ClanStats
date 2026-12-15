import { TestBed } from '@angular/core/testing';
import { Stars } from './stars';

describe('Stars', () => {
  async function render(count: number): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(Stars);
    fixture.componentRef.setInput('count', count);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('fills as many of the three stars as were earned', async () => {
    const element = await render(2);

    expect(element.querySelectorAll('svg').length).toBe(3);
    expect(element.querySelectorAll('svg.on').length).toBe(2);
  });

  it('says the number of stars in words', async () => {
    expect((await render(0)).textContent.trim()).toBe('0 stars');
    expect((await render(1)).textContent.trim()).toBe('1 star');
    expect((await render(3)).textContent.trim()).toBe('3 stars');
  });
});
