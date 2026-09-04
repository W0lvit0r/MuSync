import { api } from "@/services/authService";

export interface UserSummary {
  id: number;
  name: string;
}

export async function getUserById(id: number): Promise<UserSummary> {
  const response = await api.get<UserSummary>(`/users/${id}`);
  return response.data;
}
