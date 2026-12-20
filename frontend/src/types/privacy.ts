/** Pedido de exclusão aberto pelo titular. */
export interface DeletionStatus {
  pending: boolean;
  requestedAt: string | null;
}

/** Pedido aberto, para o admin efetivar. */
export interface DeletionRequest {
  id: string;
  userId: string;
  name: string;
  email: string;
  requestedAt: string;
}
