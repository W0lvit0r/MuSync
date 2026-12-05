import axios from "axios";
import {
  NewPasswordDTO,
  SignInDTO,
  SuccessfulLoginDTO,
  UserCreateDTO,
} from "@/types/AuthTypes";
import { saveAuthData, loadAuthData, clearAuthData } from "@/utils/storage";
import { SERVER_URL } from "@/config";

export const api = axios.create({
  baseURL: SERVER_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

api.interceptors.request.use(async (config) => {
  const auth = await loadAuthData();
  if (auth?.jwt) {
    config.headers.Authorization = `Bearer ${auth.jwt}`;
  }
  return config;
});

// A 401 on any call except the login itself means the stored token no longer
// works (expired, or the server restarted with a new secret). Drop it and go
// back to the login screen instead of leaving every view broken.
api.interceptors.response.use(undefined, async (error) => {
  const status = error?.response?.status;
  const url: string = error?.config?.url ?? "";
  if (status === 401 && !url.includes("/login/attemptLogin")) {
    const hadAuth = !!(await loadAuthData())?.jwt;
    await clearAuthData();
    if (hadAuth && typeof window !== "undefined") {
      window.location.hash = "#/login";
      window.location.reload();
    }
  }
  return Promise.reject(error);
});

export async function login(
  credentials: SignInDTO,
): Promise<SuccessfulLoginDTO> {
  try {
    const response = await api.post<SuccessfulLoginDTO>(
      "/login/attemptLogin",
      credentials,
    );
    const data = response.data;
    await saveAuthData({ id: data.id, username: data.username, jwt: data.jwt });
    return data;
  } catch (error: any) {
    console.error("❌ Login failed:", error.message);
    throw error;
  }
}

export async function register(dto: UserCreateDTO): Promise<boolean> {
  try {
    const response = await api.post<boolean>("/users/create", dto);
    return response.data;
  } catch (error: any) {
    console.error("❌ Register failed:", error.message);
    throw error;
  }
}

export async function passwordResetMail(email: string): Promise<boolean> {
  try {
    const response = await api.get<boolean>(`/users/passwordReset/${email}`);
    return response.data;
  } catch (error: any) {
    console.error("❌ Password reset mail failed:", error.message);
    throw error;
  }
}

export async function passwordReset(dto: NewPasswordDTO): Promise<boolean> {
  try {
    const response = await api.post<boolean>(`/users/passwordReset`, dto);
    return response.data;
  } catch (error: any) {
    console.error("❌ Password reset failed:", error.message);
    throw error;
  }
}

export async function logout() {
  await clearAuthData();
}
