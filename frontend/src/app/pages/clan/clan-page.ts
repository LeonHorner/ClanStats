import { Injectable, computed, inject } from '@angular/core';
import { httpResource } from '@angular/common/http';
import { ActivatedRoute } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { ApiType } from '../../api/api';
import { clanApi, clanLink } from '../../core/api-paths';
import { isTag, tagFromPath } from '../../core/clan-tag';
import { isNotFound } from '../../core/http';

/**
 * The clan of the pages under `/clans/<tag>`. Provided by {@link ClanLayout}, so that every page
 * of a clan shares one request for the clan.
 */
@Injectable()
export class ClanPage {
  private readonly params = toSignal(inject(ActivatedRoute).paramMap, { requireSync: true });
  private readonly path = computed(() => this.params().get('clanTag') ?? '');

  /** The clan's tag with `#`. */
  readonly tag = computed(() => tagFromPath(this.path()));
  readonly clan = httpResource<ApiType<'ClanResponse'>>(() =>
    isTag(this.path()) ? clanApi(this.tag()) : undefined,
  );
  /** Whether the URL names no clan that ClanStats knows. */
  readonly missing = computed(() => !isTag(this.path()) || isNotFound(this.clan.error()));

  /** Path of a resource of the clan in the API. */
  api(path = ''): string {
    return clanApi(this.tag(), path);
  }

  /** Router path of a page of the clan. */
  link(path = ''): string {
    return clanLink(this.tag(), path);
  }
}
