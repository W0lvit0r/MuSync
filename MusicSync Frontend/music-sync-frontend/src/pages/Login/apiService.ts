import axios from "axios";
import {
  NewPasswordDTO,
  SignInDTO,
  SuccessfulLoginDTO,
  UserCreateDTO,
} from "./AuthTypes";
import { saveAuthData, loadAuthData, clearAuthData } from "@/utils/storage";
import { SERVER_URL } from "@/config";

export const api = axios.create({
  baseURL: SERVER_URL,
  headers: {
    "Content-Type": "application/json",
  },
});

// ✅ Attach JWT automatically to every request if present
api.interceptors.request.use(async (config) => {
  const auth = await loadAuthData();
  if (auth?.jwt) {
    config.headers.Authorization = `Bearer ${auth.jwt}`;
  }
  return config;
});

export async function login(
  credentials: SignInDTO,
): Promise<SuccessfulLoginDTO> {
  try {
    console.log("🔐 Attempting login...");
    const response = await api.post<SuccessfulLoginDTO>(
      "/login/attemptLogin",
      credentials,
    );

    const data = response.data;

    // ✅ Save JWT + user info locally
    await saveAuthData({
      id: data.id,
      username: data.username,
      jwt: data.jwt,
    });

    console.log("✅ Login successful:", data.username);
    return data;
  } catch (error: any) {
    console.error("❌ Login failed:", error.message);
    throw error;
  }
}

export async function register(dto: UserCreateDTO): Promise<boolean> {
  try {
    console.log("🔐 Attempting login...");
    const response = await api.post<boolean>("/users/create", dto);

    const data = response.data;

    return data;
  } catch (error: any) {
    console.error("❌ Login failed:", error.message);
    throw error;
  }
}

export async function passwordResetMail(email: string): Promise<boolean> {
  try {
    console.log("🔐 Password Reset Mail...");
    const response = await api.get<boolean>(`/users/passwordReset/${email}`);

    const data = response.data;

    return data;
  } catch (error: any) {
    console.error("❌ Password Reset Mail failed:", error.message);
    throw error;
  }
}

export async function passwordReset(dto: NewPasswordDTO): Promise<boolean> {
  try {
    console.log("🔐 Password Reset...");
    const response = await api.post<boolean>(`/users/passwordReset`, dto);

    const data = response.data;

    return data;
  } catch (error: any) {
    console.error("❌ Password Reset failed:", error.message);
    throw error;
  }
}

// ✅ Optional: logout helper
export async function logout() {
  await clearAuthData();
  console.log("🔒 Logged out and cleared auth data");
}
