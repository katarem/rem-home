const all = ['admin', 'apps'] as const;

export const adminAppsQueryKeys = {
  all,
  list: [...all, 'list'] as const,
  detail: (id: string) => [...all, 'detail', id] as const,
};
