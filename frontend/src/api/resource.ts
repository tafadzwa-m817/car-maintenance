import { api } from './client';

/** Standard REST CRUD helpers for a resource base path, e.g. '/api/equipment'. */
export function crud<T>(base: string) {
  return {
    list: () => api.get<T[]>(base).then((r) => r.data),
    get: (id: string | number) => api.get<T>(`${base}/${id}`).then((r) => r.data),
    create: (values: unknown) => api.post(base, values).then((r) => r.data),
    update: (id: string | number, values: unknown) =>
      api.put(`${base}/${id}`, values).then((r) => r.data),
    remove: (id: string | number) => api.delete(`${base}/${id}`).then((r) => r.data),
  };
}
