import { api } from "@/lib/api";
import type { PageResponse } from "@/types/api";
import type {
  CreatedInvite,
  Invite,
  InviteInput,
  PublicInvite,
  SignupConfirmation,
  SignupInput,
} from "@/types/invite";
import type { SchoolOption } from "@/types/user";

const publicPath = (token: string) => `/public/invites/${encodeURIComponent(token)}`;

export const inviteService = {
  // ---------------------------------------------------------------- admin
  async list(page: number): Promise<PageResponse<Invite>> {
    const { data } = await api.get<PageResponse<Invite>>("/admin/invites", { params: { page } });
    return data;
  },

  async create(input: InviteInput): Promise<CreatedInvite> {
    const { data } = await api.post<CreatedInvite>("/admin/invites", input);
    return data;
  },

  async revoke(id: string): Promise<Invite> {
    const { data } = await api.patch<Invite>(`/admin/invites/${id}/revoke`);
    return data;
  },

  // ---------------------------------------------------------------- públicos (sem login)
  async get(token: string): Promise<PublicInvite> {
    const { data } = await api.get<PublicInvite>(publicPath(token));
    return data;
  },

  async searchSchools(token: string, search: string): Promise<SchoolOption[]> {
    const { data } = await api.get<SchoolOption[]>(`${publicPath(token)}/schools`, { params: { search } });
    return data;
  },

  /** Responde igual para e-mail novo e já cadastrado. */
  async signup(token: string, input: SignupInput): Promise<void> {
    await api.post(`${publicPath(token)}/signup`, input);
  },

  async confirm(token: string): Promise<SignupConfirmation> {
    const { data } = await api.post<SignupConfirmation>("/public/signup/confirm", { token });
    return data;
  },
};
