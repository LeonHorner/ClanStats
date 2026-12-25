import { PLATFORM_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { CLOCK } from './clock';
import { SCENE_STORAGE_KEY, SceneService } from './scene.service';

describe('SceneService', () => {
  const root = document.documentElement;
  let hour: number;

  beforeEach(() => {
    localStorage.clear();
    root.removeAttribute('data-scene');
    hour = 12;
    TestBed.configureTestingModule({
      providers: [{ provide: CLOCK, useValue: () => new Date(2026, 0, 15, hour) }],
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
    localStorage.clear();
    root.removeAttribute('data-scene');
  });

  it('follows the clock of the visitor by default', () => {
    const scene = TestBed.inject(SceneService);

    scene.refresh();
    expect(root.getAttribute('data-scene')).toBe('day');

    hour = 22;
    scene.refresh();
    expect(root.getAttribute('data-scene')).toBe('night');
  });

  it('leaves the scene to the theme when the visitor wants that, and remembers it', () => {
    const scene = TestBed.inject(SceneService);
    scene.refresh();

    scene.choose('theme');

    expect(scene.preference()).toBe('theme');
    expect(root.hasAttribute('data-scene')).toBe(false);
    expect(localStorage.getItem(SCENE_STORAGE_KEY)).toBe('theme');
  });

  it('starts with the stored choice and forgets it when going back to the clock', () => {
    localStorage.setItem(SCENE_STORAGE_KEY, 'theme');
    const scene = TestBed.inject(SceneService);
    expect(scene.preference()).toBe('theme');

    scene.choose('clock');

    expect(root.getAttribute('data-scene')).toBe('day');
    expect(localStorage.getItem(SCENE_STORAGE_KEY)).toBeNull();
  });

  it('applies the choice for this visit when storage is disabled', () => {
    const disabled = () => {
      throw new Error('disabled');
    };
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(disabled);
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(disabled);
    vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const scene = TestBed.inject(SceneService);

    scene.choose('theme');

    expect(scene.preference()).toBe('theme');
  });

  it('leaves the page alone on the server, whose clock is not the one of the visitor', () => {
    TestBed.overrideProvider(PLATFORM_ID, { useValue: 'server' });
    const scene = TestBed.inject(SceneService);

    scene.choose('theme');
    scene.choose('clock');

    expect(root.hasAttribute('data-scene')).toBe(false);
    expect(localStorage.getItem(SCENE_STORAGE_KEY)).toBeNull();
  });
});
