import { QueryClient } from '@tanstack/react-query';

import { ApiFailure } from '../services/errors';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      retry: (count, error) => count < 2 && error instanceof ApiFailure && error.isTemporary && error.status !== 401,
    },
  },
});
