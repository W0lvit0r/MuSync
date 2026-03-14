import { Store } from "@tauri-apps/plugin-store";
import { AuthData } from "../pages/Login/AuthTypes";

let store: Store | null = null;

async function getStore() {
    if (!store) {
        store = await Store.load(".auth.dat");
    }
    return store;
}

export async function saveAuthData(data: AuthData) {
    const s = await getStore();
    await s.set("auth", data);
    await s.save();
}

export async function loadAuthData(): Promise<AuthData | null> {
    const s = await getStore();
    const data = await s.get<AuthData>("auth");
    return data ?? null;
}

export async function clearAuthData() {
    const s = await getStore();
    await s.delete("auth");
    await s.save();
}