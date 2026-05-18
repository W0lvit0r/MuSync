export interface NewPasswordDTO {
  newPassword: string;
  confirmedPassword: string;
  email: string;
  code: string;
}

export interface SignInDTO {
  userName: string;
  loginCode: string;
}

export interface UserCreateDTO {
  name: string;
  email: string;
  loginCode: string;
  inviteCode: string;
  campaignIds: number[];
}

export interface SuccessfulLoginDTO {
  id: number;
  username: string;
  jwt: string;
}

export interface AuthData {
  id: number;
  username: string;
  jwt: string;
}
