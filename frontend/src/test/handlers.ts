import type { RequestHandler } from 'msw';

/** Default API handlers shared by all tests; tests override them with `server.use(...)`. */
export const handlers: RequestHandler[] = [];
