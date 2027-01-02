// Each factory returns one GET. All page numbers are zero-based.
const integer = (min, max) => min + Math.floor(Math.random() * (max - min + 1));
const pageNumber = max => Math.random() < 0.6 ? 0 : integer(1, max);

function page(path, number, size, matches = () => true) {
  const separator = path.includes('?') ? '&' : '?';
  return {
    path: `${path}${separator}page=${number}&size=${size}`,
    valid: data => data.page === number && data.size === size &&
      Array.isArray(data.content) && data.content.length > 0 &&
      data.content.length <= size && data.content.every(matches),
  };
}

export const mixed = {
  items: () => page('/items', pageNumber(24), 20, item => item.type === 'TASK'),
  comments: () => {
    // Tasks 1–11 include stress fixtures. Each other task has 60 roots.
    const id = integer(12, 500);
    return page(`/items/TASK/${id}/comments`, pageNumber(11), 5,
      root => root.parentId === null && Array.isArray(root.replies));
  },
  mentions: () => {
    const prefix = 'bulk' + integer(1, 9);
    return page('/users?q=' + prefix, 0, 10, user => user.username.startsWith(prefix));
  },
  history: () => page('/notifications', pageNumber(49), 20),
  filtered: () => {
    const status = Math.random() < 0.7 ? 'FAILED' : 'SENT';
    const userId = integer(1, 100);
    return page(`/notifications?status=${status}&userId=${userId}`, pageNumber(2), 20,
      row => row.status === status && row.user.id === userId);
  },
  statistics: () => ({
    path: '/notifications/statistics',
    valid: data => data.totalCount > 0 &&
      Object.values(data.statusCounts).reduce((total, n) => total + n, 0) === data.totalCount &&
      Number.isFinite(data.sentPercentage) && Number.isFinite(data.failedPercentage),
  }),
};

export const heavy = {
  wide: () => ({
    path: '/comments/1',
    valid: root => root.id === 1 && root.replies.length >= 10000 &&
      root.replies.every(reply => reply.parentId === 1),
  }),
  deep: () => ({
    path: '/comments/40500/root-thread?itemType=TASK&itemId=2',
    valid: root => {
      if (root.id !== 2) return false;
      // Follow the seeded branch even if other replies have since been added.
      let node = root;
      for (let id = 40001; id <= 40500; id++) {
        const next = node.replies.find(reply => reply.id === id);
        if (!next || next.parentId !== node.id) return false;
        node = next;
      }
      return true;
    },
  }),
};

// One shuffled cycle per VU keeps the mix predictable even at low concurrency.
const cycle = [
  'items', 'items', 'items', 'items',
  'comments', 'comments', 'comments', 'comments', 'comments', 'comments',
  'mentions', 'mentions', 'mentions',
  'history', 'history', 'history',
  'filtered', 'filtered', 'statistics', 'statistics',
];

export function nextEndpoint(iteration) {
  const index = iteration % cycle.length;
  if (index === 0) {
    for (let i = cycle.length - 1; i > 0; i--) {
      const j = integer(0, i);
      [cycle[i], cycle[j]] = [cycle[j], cycle[i]];
    }
  }
  return cycle[index];
}
