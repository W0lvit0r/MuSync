import { useState } from "react";

import { passwordReset, passwordResetMail } from "@/services/authService";
import { NewPasswordDTO } from "@/types/AuthTypes";

interface RegisterDialogProps {
  open: boolean;
  onClose: () => void;
}

export default function PasswordResetDialog({
  open,
  onClose,
}: RegisterDialogProps) {
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmedPassword, setConfirmedPassword] = useState("");

  const [codeIsSent, setCodeIsSent] = useState(false);

  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  if (!open) return null;

  const handleEmailSend = async () => {
    try {
      const result = await passwordResetMail(email);
      if (result) {
        setCodeIsSent(true);
        setError("");
        setMessage("Reset email sent! Please check your inbox.");
      } else {
        setMessage("");
        setError(
          "No registration possible. Check if the email and invite-code are valid.",
        );
      }
    } catch (error) {
      setMessage("");
      setError("Invalid credentials or network error.");
    }
  };

  const handleReset = async () => {
    if (!validation) {
      return;
    }

    const dto: NewPasswordDTO = {
      newPassword: newPassword,
      confirmedPassword: confirmedPassword,
      email: email,
      code: code,
    };

    try {
      const result = await passwordReset(dto);
      if (result) {
        setCodeIsSent(false);
        setError("");
        setMessage("Your password has been reset successfully.");
        setTimeout(() => onClose(), 1500);
      } else {
        setMessage("");
        setError("Invalid or expired reset code, or the passwords don't match.");
      }
    } catch (error) {
      setMessage("");
      setError("Invalid credentials or network error.");
    }
  };

  //TODO: Check if it works
  const validation = () => {
    if (newPassword !== confirmedPassword) {
      setError("The passwords don't match.");
      return false;
    }
    if (newPassword.length < 8) {
      setError("The password is shorter than 8 characters.");
      return false;
    }
    if (code.length == 0) {
      setError('Field "Code" is empty.');
      return false;
    }
    return true;
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="flex items-center justify-center bg-[#0B0B0B] text-[#EDEDED]">
        <div className="w-full max-w-sm border border-black bg-[#151515] p-8 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
          <h1 className="mb-6 text-center text-3xl tracking-wide">
            Request password Reset
          </h1>

          {error && (
            <div className="mb-4 border border-red-900 bg-[#220000] px-3 py-2 text-sm text-red-400">
              {error}
            </div>
          )}

          {message && (
            <div className="mb-4 border border-green-900 bg-[#002200] px-3 py-2 text-sm text-green-400">
              {message}
            </div>
          )}

          <div className="mb-4">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Email of Account
            </label>
            <input
              type="text"
              className="w-text-[#EDEDED] full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
            <button
              onClick={handleEmailSend}
              className="w-full border border-black bg-[#1E1E1E] py-2 text-lg tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#2A2A2A]"
            >
              Send Reset Email
            </button>
          </div>

          <div className="mb-6">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Code (as sent in email)
            </label>
            <input
              disabled={!codeIsSent}
              type="password"
              className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={code}
              onChange={(e) => setCode(e.target.value)}
            />
          </div>

          <div className="mb-6">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              New Password
            </label>
            <input
              disabled={!codeIsSent}
              type="text"
              className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
          </div>

          <div className="mb-6">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Confirm new Password
            </label>
            <input
              disabled={!codeIsSent}
              type="text"
              className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={confirmedPassword}
              onChange={(e) => setConfirmedPassword(e.target.value)}
            />
          </div>

          <button
            onClick={handleReset}
            className="w-full border border-black bg-[#1E1E1E] py-2 text-lg tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#2A2A2A]"
          >
            Register
          </button>

          <button
            onClick={onClose}
            className="border border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            Cancel
          </button>
        </div>
      </div>
    </div>
  );
}
