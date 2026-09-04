interface InventoryPlayerViewProps {
  campaignId: number;
  isOwner: string;
}

export default function InventoryPlayerView(_props: InventoryPlayerViewProps) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-[#0B0B0B] text-[#EDEDED]">
      <p className="text-gray-600">Inventory player view — coming soon.</p>
    </div>
  );
}
