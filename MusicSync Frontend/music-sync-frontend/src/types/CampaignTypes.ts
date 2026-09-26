export interface CampaignDTO {
  id?: number;
  name: string;
  passcode: string;
  ownerId: number;
  userIds: number[];
  coOwnerIds: number[];
}

export interface JoinCampaignDTO {
  userId: number;
  passcode: string;
}
