import { useQuery } from '@tanstack/react-query';

import { request } from '../../services/api';

export type Role = 'OWNER' | 'ADMIN' | 'MEMBER';

export interface Household {
  id: number;
  name: string;
  myRole: Role;
}

export interface Member {
  userId: number;
  name: string;
  role: Role;
  joinedAt: string;
}

export interface Invitation {
  id: number;
  role: Role;
  expiresAt: string;
  maxUses: number;
  usedCount: number;
}

export const ROLE_LABEL: Record<Role, string> = { OWNER: 'Owner', ADMIN: 'Admin', MEMBER: 'Member' };

export function useHouseholds() {
  return useQuery({ queryKey: ['households'], queryFn: () => request<Household[]>({ url: '/households' }) });
}

export function useHousehold(id: number) {
  const households = useHouseholds();
  return households.data?.find((h) => h.id === id);
}

export function useMembers(id: number) {
  return useQuery({
    queryKey: ['members', id],
    queryFn: () => request<Member[]>({ url: `/households/${id}/members` }),
  });
}

export function useInvitations(id: number, enabled: boolean) {
  return useQuery({
    queryKey: ['invitations', id],
    queryFn: () => request<Invitation[]>({ url: `/households/${id}/invitations` }),
    enabled,
  });
}
