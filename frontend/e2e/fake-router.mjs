// The router of an installation for end-to-end tests: `/api` answers with invented data, every
// other request goes to the server-side rendering server. Times are relative to the start, so
// the tests do not depend on the date: a Clan Games event and a war are always running.
import http from 'node:http';

const PORT = Number(process.env.PORT ?? 4310);
const RENDERER = new URL(process.env.RENDERER_URL ?? 'http://localhost:4311');
const HOUR = 3_600_000;
const DAY = 24 * HOUR;
const now = Date.now();
const iso = (ms) => new Date(Math.floor(ms / 1000) * 1000).toISOString().replace('.000Z', 'Z');

const CLAN = { tag: '#2PQ0LY', name: 'Example Clan' };
const OTHER = { tag: '#9QGRJC', name: 'Example Two' };
// No longer followed: only its earlier Clan Games are left.
const FORMER = { tag: '#YYLQ2', name: 'Former Clan' };
// [name, tag, role, Town Hall, Clan Games points of the running event]
const MEMBERS = [
  ['Aurora', '#8YQ2PL', 'leader', 16, 4000],
  ['Bergfried', '#LQ9UVC', 'co_leader', 16, 2400],
  ['Nordlicht', '#J0Q9UC', 'elder', 15, 1100],
  ['Kiesel', '#P2Y8GR', 'elder', 14, 820],
  ['Sturmzahn', '#Y8L2RV', 'member', 13, 1000],
  ['Moosbart', '#90LJQP', 'member', 12, 330],
];
const OPPONENTS = ['#U9C2PJ', '#R2YQ8V', '#C2V9QJ', '#G8P0LU', '#Q8RJ2C', '#PLRGY2'];

const games = { start: iso(now - 3 * DAY - 2 * HOUR), end: iso(now + 3 * DAY - 2 * HOUR) };
const previousGames = { start: iso(now - 33 * DAY), end: iso(now - 27 * DAY) };
const gamesResults = (running) =>
  MEMBERS.map(([name, tag, , , points]) => {
    const total = running ? points : Math.min(4000, points + 300);
    return {
      name,
      tag,
      points: total,
      pointsInAllEvents: points + Math.min(4000, points + 300),
      reachedCap: total >= 4000,
      target: 1000,
      targetStatus: total >= 1000 ? 'reached' : running ? 'in_progress' : 'missed',
      lateJoin:
        running && name === 'Moosbart'
          ? { day: 3, joinedAt: iso(now - DAY), remainingSeconds: 3 * 86_400 + 20 * 3600 }
          : null,
    };
  });

const war = (preparationStartTime, state, result, opponent, league = null) => ({
  attacksPerMember: league ? 1 : 2,
  teamSize: MEMBERS.length,
  state,
  result,
  preparationStartTime,
  startTime: iso(Date.parse(preparationStartTime) + DAY),
  endTime: iso(Date.parse(preparationStartTime) + 2 * DAY),
  clan: { ...CLAN, stars: 12, destruction: 78.4, badgeUrl: null },
  opponent: { name: opponent, tag: '#QQ2RJC', stars: 10, destruction: 70.1, badgeUrl: null },
  league,
});
const currentWar = war(iso(now - 30 * HOUR), 'in_war', null, 'Rival Clan');
const earlierWar = war(iso(now - 6 * DAY), 'ended', 'win', 'Old Rival');
const participants = MEMBERS.flatMap(([name, tag, , townHallLevel], index) => [
  {
    name,
    tag,
    side: 'clan',
    mapPosition: index + 1,
    townHallLevel,
    attacks:
      index % 3 === 2
        ? []
        : [
            {
              defenderTag: OPPONENTS[index],
              stars: 3 - (index % 2),
              destruction: 100 - index * 5,
              order: index + 1,
              durationSeconds: 120,
            },
          ],
  },
  {
    name: 'Gegner ' + (index + 1),
    tag: OPPONENTS[index],
    side: 'opponent',
    mapPosition: index + 1,
    townHallLevel: 14,
    attacks: [],
  },
]);

const season = {
  season: iso(now).slice(0, 7),
  state: 'ended',
  wars: 3,
  wins: 2,
  losses: 1,
  ties: 0,
  stars: 60,
  attacks: 17,
  missedAttacks: 1,
};
const leagueWars = [1, 2, 3].map((round) =>
  war(
    iso(now - (12 - round) * DAY),
    'ended',
    round === 2 ? 'lose' : 'win',
    'League Rival ' + round,
    {
      season: season.season,
      round,
    },
  ),
);

const weekend = {
  startTime: iso(now - 4 * DAY),
  endTime: iso(now - DAY),
  state: 'ended',
  capitalTotalLoot: 154_200,
  raidsCompleted: 5,
  totalAttacks: 34,
  unusedAttacks: 2,
  attackers: 6,
  enemyDistrictsDestroyed: 38,
  offensiveReward: 1000,
  defensiveReward: 240,
};

const seasonStart = iso(Date.UTC(new Date(now).getUTCFullYear(), new Date(now).getUTCMonth(), 1));
const clanSummary = (clan, memberCount) => ({
  ...clan,
  memberCount,
  badgeUrl: null,
  tracked: clan !== FORMER,
});
const family = {
  id: 'example',
  name: 'Example Family',
  clans: [clanSummary(CLAN, MEMBERS.length), clanSummary(OTHER, 31)],
};
const months = Array.from({ length: 6 }, (_, index) =>
  iso(Date.UTC(new Date(now).getUTCFullYear(), new Date(now).getUTCMonth() - index, 1)).slice(0, 7),
);

const clanPath = '/api/v1/clans/2PQ0LY';
const formerPath = '/api/v1/clans/YYLQ2';
const routes = {
  '/api/v1/clans': [
    clanSummary(CLAN, MEMBERS.length),
    clanSummary(OTHER, 31),
    clanSummary(FORMER, 0),
  ],
  '/api/v1/families': [family],
  '/api/v1/families/example': family,
  '/api/v1/families/example/history': {
    clanGames: months.map((month, index) => ({
      eventStart: month + '-22T08:00:00Z',
      eventEnd: month + '-28T08:00:00Z',
      participants: 40,
      playersAtCap: 2,
      totalPoints: 60_000 + index * 3000,
    })),
    members: months.map((month, index) => ({ month, members: 37 - index, clans: [] })),
    wars: months.map((month, index) => ({
      month,
      wars: 8,
      wins: 5 - (index % 2),
      losses: 3,
      ties: 0,
    })),
  },
  [clanPath]: {
    ...CLAN,
    memberCount: MEMBERS.length,
    tracked: true,
    formerlyTracked: false,
    updatedAt: iso(now),
    badgeUrl: null,
  },
  [clanPath + '/members']: MEMBERS.map(([name, tag, role, townHallLevel], index) => ({
    name,
    tag,
    role,
    townHallLevel,
    joinedAt: iso(now - (300 - index * 40) * DAY),
  })),
  [clanPath + '/clan-games']: {
    items: [
      { ...games, participants: 6, playersAtCap: 1, pointsCap: 4000, totalPoints: 9650 },
      { ...previousGames, participants: 6, playersAtCap: 1, pointsCap: 4000, totalPoints: 11_450 },
    ],
    nextCursor: null,
  },
  [`${clanPath}/clan-games/${games.start}`]: gamesResults(true),
  [`${clanPath}/clan-games/${previousGames.start}`]: gamesResults(false),
  [`${clanPath}/clan-games/${games.start}/days`]: {
    days: [1, 2, 3, 4].map((day) => ({
      day,
      start: games.start,
      end: games.end,
      points: 3500 - day * 500,
    })),
    players: [],
  },
  [`${clanPath}/clan-games/${previousGames.start}/days`]: {
    days: [1, 2, 3, 4, 5, 6].map((day) => ({
      day,
      start: previousGames.start,
      end: previousGames.end,
      points: 2500 - day * 100,
    })),
    players: [],
  },
  [clanPath + '/wars']: { items: [currentWar, earlierWar, ...leagueWars], nextCursor: null },
  [`${clanPath}/wars/${currentWar.preparationStartTime}`]: { war: currentWar, participants },
  [`${clanPath}/wars/${earlierWar.preparationStartTime}`]: { war: earlierWar, participants },
  ...Object.fromEntries(
    leagueWars.map((leagueWar) => [
      `${clanPath}/wars/${leagueWar.preparationStartTime}`,
      { war: leagueWar, participants },
    ]),
  ),
  [clanPath + '/war-league']: [season],
  [`${clanPath}/war-league/${season.season}`]: {
    season,
    wars: leagueWars,
    members: MEMBERS.map(([name, tag], index) => ({
      name,
      tag,
      stars: 9 - index,
      attacks: index === 4 ? 2 : 3,
      missedAttacks: index === 4 ? 1 : 0,
      wars: 3,
      destruction: 280 - index * 10,
    })),
  },
  [clanPath + '/raid-weekends']: { items: [weekend], nextCursor: null },
  [`${clanPath}/raid-weekends/${weekend.startTime}`]: {
    weekend,
    members: MEMBERS.map(([name, tag], index) => ({
      name,
      tag,
      attacks: index === 5 ? 4 : 6,
      attackLimit: 6,
      unusedAttacks: index === 5 ? 2 : 0,
      capitalLoot: 28_400 - index * 2100,
    })),
  },
  [clanPath + '/donations/seasons']: [{ start: seasonStart, end: null }],
  [clanPath + '/donations']: {
    from: seasonStart,
    to: iso(now),
    members: MEMBERS.map(([name, tag], index) => ({
      name,
      tag,
      donated: 2140 - index * 190,
      received: 600 + index * 70,
    })),
  },
  [clanPath + '/donations/history']: {
    from: seasonStart,
    to: iso(now),
    interval: 'week',
    buckets: [{ start: seasonStart, donated: 6200, received: 5100 }],
  },
  [formerPath]: {
    ...FORMER,
    memberCount: 0,
    tracked: false,
    formerlyTracked: true,
    updatedAt: iso(now),
    badgeUrl: null,
  },
  [formerPath + '/members']: [],
  [formerPath + '/clan-games']: {
    items: [
      { ...previousGames, participants: 6, playersAtCap: 1, pointsCap: 4000, totalPoints: 11_450 },
    ],
    nextCursor: null,
  },
  [`${formerPath}/clan-games/${previousGames.start}`]: gamesResults(false),
  [`${formerPath}/clan-games/${previousGames.start}/days`]: { days: [], players: [] },
  [formerPath + '/wars']: { items: [], nextCursor: null },
  [formerPath + '/raid-weekends']: { items: [], nextCursor: null },
  [formerPath + '/donations']: { from: seasonStart, to: iso(now), members: [] },
  '/api/v1/players/90LJQP': {
    tag: '#90LJQP',
    name: 'Moosbart',
    townHallLevel: 12,
    updatedAt: iso(now),
    clan: { ...CLAN, role: 'member', joinedAt: iso(now - DAY) },
  },
  '/api/v1/players/90LJQP/clan-games': {
    items: gamesResults(true)
      .filter((result) => result.name === 'Moosbart')
      .map((result) => ({
        ...result,
        clanName: CLAN.name,
        clanTag: CLAN.tag,
        ...games,
        pointsCap: 4000,
        pointsPerDay: [],
      })),
    nextCursor: null,
  },
  '/api/v1/players/90LJQP/wars': {
    items: [{ war: currentWar, mapPosition: 6, attacks: [] }],
    nextCursor: null,
  },
  '/api/v1/players/90LJQP/donations': {
    from: seasonStart,
    to: iso(now),
    days: [{ date: iso(now).slice(0, 10), donated: 150, received: 250 }],
  },
  '/api/v1/players/90LJQP/donations/history': {
    from: seasonStart,
    to: iso(now),
    interval: 'month',
    buckets: [],
  },
};

// The last one left and is in no clan that ClanStats follows.
const PLAYERS = [
  ...MEMBERS.map(([name, tag]) => ({ name, tag, clan: CLAN })),
  { name: 'Wanderfalke', tag: '#C8Y2GQ', clan: null },
];
const searchPlayers = (query) => ({
  items: PLAYERS.filter((player) =>
    [player.name, player.tag].some((text) => text.toLowerCase().includes(query.toLowerCase())),
  ),
  nextCursor: null,
});

function answer(request, response) {
  const url = new URL(request.url, 'http://localhost');
  const path = decodeURIComponent(url.pathname);
  const body =
    path === '/api/v1/players' ? searchPlayers(url.searchParams.get('query') ?? '') : routes[path];
  response.setHeader('content-type', 'application/json');
  if (body === undefined) {
    response.statusCode = 404;
    response.end(JSON.stringify({ status: 404, title: 'Not Found' }));
    return;
  }
  response.end(JSON.stringify(body));
}

function forward(request, response) {
  const upstream = http.request(
    {
      host: RENDERER.hostname,
      port: RENDERER.port,
      path: request.url,
      method: request.method,
      headers: request.headers,
    },
    (reply) => {
      response.writeHead(reply.statusCode ?? 502, reply.headers);
      reply.pipe(response);
    },
  );
  upstream.on('error', () => {
    response.writeHead(502);
    response.end();
  });
  request.pipe(upstream);
}

http
  .createServer((request, response) => {
    if (request.url?.startsWith('/api/')) {
      answer(request, response);
    } else {
      forward(request, response);
    }
  })
  .listen(PORT);
