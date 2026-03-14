export interface SignInDTO {
  userName: string;
  loginCode: string;
}

export interface UserCreateDTO {
  name: string;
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
