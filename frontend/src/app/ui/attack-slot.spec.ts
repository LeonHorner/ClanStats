import { TestBed } from '@angular/core/testing';
import { Attack, AttackSlot } from './attack-slot';

describe('AttackSlot', () => {
  async function render(attack: Attack): Promise<HTMLElement> {
    const fixture = TestBed.createComponent(AttackSlot);
    fixture.componentRef.setInput('attack', attack);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  const text = (element: HTMLElement) => element.textContent.replace(/\s+/g, ' ').trim();

  it('shows stars and destruction of a used attack', async () => {
    const element = await render({ kind: 'used', stars: 2, destruction: 87.5 });

    expect(text(element)).toBe('2 stars 87.5%');
    expect(element.classList).toContain('is-used');
  });

  it('shows which base of the opponent was attacked', async () => {
    const element = await render({ kind: 'used', stars: 3, destruction: 100, defenderPosition: 4 });

    expect(text(element)).toBe('→ 4 against position 4 3 stars 100%');
    expect(element.querySelector('.target')?.getAttribute('aria-hidden')).toBe('true');
  });

  it('says that an attack is still open or was missed', async () => {
    expect(text(await render({ kind: 'open', stars: 0, destruction: 0 }))).toBe('open');
    const missed = await render({ kind: 'missed', stars: 0, destruction: 0 });
    expect(text(missed)).toBe('missed');
    expect(missed.classList).toContain('is-missed');
  });
});
