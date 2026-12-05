import { useState } from "react";

import { login } from "@/services/authService";
import { SignInDTO } from "@/types/AuthTypes";
import { useNavigate } from "react-router-dom";
import RegisterDialog from "./RegisterDialog";
import PasswordResetDialog from "./PasswordResetDialog";

interface LoginViewProps {
  onLoginSuccess: (authData: any) => void;
}

export default function LoginView({ onLoginSuccess }: LoginViewProps) {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");

  const [isRegisterDialogOpen, setisRegisterDialogOpen] = useState(false);
  const [isPasswordResetDialogOpen, setisPasswordResetDialogOpen] =
    useState(false);

  const navigate = useNavigate();

  const handleLogin = async () => {
    const credentials: SignInDTO = { userName: username, loginCode: password };
    try {
      const result = await login(credentials);
      onLoginSuccess(result);
      navigate("/campaigns");
    } catch (error) {
      console.error("Login failed:", error);
      const status = (error as { response?: { status?: number } })?.response?.status;
      if (status === 403) {
        setError("Your account hasn't been approved yet.");
      } else if (status === 429) {
        setError("Too many failed attempts. Please try again later.");
      } else {
        setError("Invalid credentials or network error.");
      }
    }
  };

  return (
    <div className="flex h-screen items-center justify-center bg-[#0B0B0B] text-[#EDEDED]">
      <div className="w-full max-w-sm border border-black bg-[#151515] p-8 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
        <h1 className="mb-6 text-center text-3xl tracking-wide">MusicSync</h1>

        {error && (
          <div className="mb-4 border border-red-900 bg-[#220000] px-3 py-2 text-sm text-red-400">
            {error}
          </div>
        )}

        <div className="mb-4">
          <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
            Username
          </label>
          <input
            type="text"
            className="w-text-[#EDEDED] full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
          />
        </div>

        <div className="mb-6">
          <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
            Password
          </label>
          <input
            type="password"
            className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </div>

        <button
          onClick={handleLogin}
          className="w-full border border-black bg-[#1E1E1E] py-2 text-lg tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#2A2A2A]"
        >
          Connect
        </button>

        <button
          onClick={() => setisRegisterDialogOpen(true)}
          className="w-full border border-black bg-[#1E1E1E] py-2 text-lg tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#2A2A2A]"
        >
          Register an account
        </button>

        <button
          onClick={() => setisPasswordResetDialogOpen(true)}
          className="w-full border border-black bg-[#1E1E1E] py-2 text-lg tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#2A2A2A]"
        >
          Forgot Password
        </button>

        <RegisterDialog
          open={isRegisterDialogOpen}
          onCreate={() => setisRegisterDialogOpen(false)}
          onClose={() => setisRegisterDialogOpen(false)}
        />

        <PasswordResetDialog
          open={isPasswordResetDialogOpen}
          onClose={() => setisPasswordResetDialogOpen(false)}
        />
      </div>
    </div>
  );
}
