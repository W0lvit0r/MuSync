// src/context/AuthContext.tsx
import { createContext, useState, useContext, ReactNode } from "react";
import type { SuccessfulLoginDTO } from "../pages/Login/AuthTypes";


interface AuthContextType {
    user: SuccessfulLoginDTO | null;
    login: (user: SuccessfulLoginDTO) => void;
    logout: () => void;
}

const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
    const [user, setUser] = useState<SuccessfulLoginDTO | null>(null);

    const login = (u: SuccessfulLoginDTO) => setUser(u);
    const logout = () => setUser(null);

    return (
        <AuthContext.Provider value={{ user, login, logout }}>
            {children}
        </AuthContext.Provider>
    );
}

export function useAuth() {
    const context = useContext(AuthContext);
    if (!context) throw new Error("useAuth must be used within AuthProvider");
    return context;
}