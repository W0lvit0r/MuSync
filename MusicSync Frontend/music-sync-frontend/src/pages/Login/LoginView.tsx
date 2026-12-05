import { FormEvent, useState } from "react";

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

  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleLogin = async (event?: FormEvent) => {
    event?.preventDefault();
    if (isSubmitting) return;
    setError("");
    setIsSubmitting(true);
    const credentials: SignInDTO = { userName: username, loginCode: password };
    try {
      const result = await login(credentials);
      onLoginSuccess(result);
      navigate("/campaigns");
    } catch (error) {
      console.error("Login failed:", error);
      const response = (error as { response?: { status?: number } })?.response;
      if (!response) {
        setError("Can't reach the server. Is the backend running?");
      } else if (response.status === 401) {
        setError("Wrong user name or password.");
      } else if (response.status === 403) {
        setError("Your account hasn't been approved yet.");
      } else if (response.status === 429) {
        setError("Too many failed attempts. Please try again later.");
      } else {
        setError("Login failed. Please try again.");
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const inputClass =
    "w-full border border-[#333333] bg-[#0E0E0E] px-4 py-3 text-lg text-[#EDEDED] outline-none transition-colors placeholder:text-[#5A5A5A] hover:border-[#444444] focus:border-[#8A8A8A] focus:bg-[#141414]";
  const secondaryButtonClass =
    "flex-1 border border-black bg-[#1A1A1A] px-3 py-2.5 text-base tracking-wide text-[#BDBDBD] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#242424] hover:text-[#EDEDED]";

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#0B0B0B] px-6 text-[#EDEDED]">
      <div className="w-full max-w-lg border border-[#262626] bg-[#151515] px-10 py-12 shadow-[inset_0_1px_0_rgba(255,255,255,0.05),0_24px_64px_rgba(0,0,0,0.6)]">
        <h1 className="mb-2 text-center text-5xl tracking-wide">MusicSync</h1>
        <p className="mb-10 text-center text-base text-[#8A8A8A]">
          Sign in to your campaigns
        </p>

        {error && (
          <div
            role="alert"
            className="mb-6 border border-red-900 bg-[#220000] px-4 py-3 text-base text-red-400"
          >
            {error}
          </div>
        )}

        <form onSubmit={handleLogin} noValidate>
          <div className="mb-5">
            <label
              htmlFor="login-username"
              className="mb-2 block text-base tracking-wide text-[#EDEDED]"
            >
              Username
            </label>
            <input
              id="login-username"
              type="text"
              autoComplete="username"
              autoFocus
              className={inputClass}
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </div>

          <div className="mb-8">
            <label
              htmlFor="login-password"
              className="mb-2 block text-base tracking-wide text-[#EDEDED]"
            >
              Password
            </label>
            <input
              id="login-password"
              type="password"
              autoComplete="current-password"
              className={inputClass}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full border border-black bg-[#2A2A2A] py-3.5 text-xl tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#363636] disabled:cursor-wait disabled:opacity-60"
          >
            {isSubmitting ? "Connecting…" : "Connect"}
          </button>
        </form>

        <div className="mt-4 flex gap-3">
          <button
            type="button"
            onClick={() => setisRegisterDialogOpen(true)}
            className={secondaryButtonClass}
          >
            Register an account
          </button>

          <button
            type="button"
            onClick={() => setisPasswordResetDialogOpen(true)}
            className={secondaryButtonClass}
          >
            Forgot Password
          </button>
        </div>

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
