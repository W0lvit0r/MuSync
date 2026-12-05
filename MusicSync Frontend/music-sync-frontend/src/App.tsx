import "./App.css";
import { useEffect, useState } from "react";
import { HashRouter, Routes, Route, Navigate } from "react-router-dom";
import LoginView from "./pages/Login/LoginView";
import CampaignView from "./pages/Login/Campaign/CampaignView";
import { clearAuthData, loadAuthData } from "./utils/storage";
import { isTokenUsable } from "./utils/authToken";
import DashboardViewWrapper from "./pages/MuSync/Dashboard/DashboardViewWrapper";
import HomepageView from "./pages/Homepage/HomepageView";
import InventoryView from "./pages/Inventory/InventoryView";
import PotionCraftView from "./pages/PotionCraft/PotionCraftView";
import SchedulingView from "./pages/Scheduling/SchedulingView";
import ConsentSheetView from "./pages/ConsentSheet/ConsentSheetView";
import NotesView from "./pages/Notes/NotesView";
import CharacterSheetView from "./pages/CharacterSheet/CharacterSheetView";
import CharacterSelectorView from "./pages/CharacterSheet/CharacterSelectorView";
import CharacterEditorView from "./pages/CharacterEditor/CharacterEditorView";
import CampaignShellLayout from "./pages/CampaignShellLayout";
import DmSpaceView from "./pages/DmSpace/DmSpaceView";
import DmSpaceClassesView from "./pages/DmSpace/DmSpaceClassesView";
import DmSpaceSpellsView from "./pages/DmSpace/DmSpaceSpellsView";
import DmSpaceSubclassesView from "./pages/DmSpace/DmSpaceSubclassesView";
import DmSpaceSpeciesView from "./pages/DmSpace/DmSpaceSpeciesView";
import DmSpaceFeatsView from "./pages/DmSpace/DmSpaceFeatsView";
import DmSpaceBackgroundsView from "./pages/DmSpace/DmSpaceBackgroundsView";

export default function App() {
  const [auth, setAuth] = useState<any | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    async function fetchAuth() {
      try {
        const data = await loadAuthData();
        if (data && !isTokenUsable(data.jwt)) {
          // Expired or from an older server version: log in again.
          await clearAuthData();
          setAuth(null);
        } else {
          setAuth(data);
        }
      } catch (e) {
        console.error("Auth loading failed:", e);
      } finally {
        setLoading(false);
      }
    }
    fetchAuth();
  }, []);

  if (loading) return <div className="p-6 text-white">Loading...</div>;

  return (
    <HashRouter>
      <Routes>
        <Route path="/login" element={<LoginView onLoginSuccess={setAuth} />} />
        <Route
          path="/campaigns"
          element={auth ? <CampaignView /> : <Navigate to="/login" replace />}
        />
        <Route element={<CampaignShellLayout auth={auth} />}>
          <Route
            path="/homepage/:campaignId/:isOwner"
            element={<HomepageView />}
          />
          <Route
            path="/musync/dashboard/:campaignId/:isOwner"
            element={<DashboardViewWrapper />}
          />
          <Route
            path="/inventory/:campaignId/:isOwner"
            element={<InventoryView />}
          />
          <Route
            path="/potioncraft/:campaignId/:isOwner"
            element={<PotionCraftView />}
          />
          <Route
            path="/scheduling/:campaignId/:isOwner"
            element={<SchedulingView />}
          />
          <Route
            path="/consentsheets/:campaignId/:isOwner"
            element={<ConsentSheetView />}
          />
          <Route
            path="/charactersheet/:campaignId/:isOwner"
            element={<CharacterSelectorView />}
          />
          <Route
            path="/charactersheet/:campaignId/:isOwner/new"
            element={<CharacterEditorView />}
          />
          <Route
            path="/charactersheet/:campaignId/:isOwner/:characterId"
            element={<CharacterSheetView />}
          />
          <Route
            path="/charactersheet/:campaignId/:isOwner/:characterId/edit"
            element={<CharacterEditorView />}
          />
          <Route path="/notes/:campaignId/:isOwner" element={<NotesView />} />
          <Route
            path="/dm-space/:campaignId/:isOwner"
            element={<DmSpaceView />}
          />
          <Route
            path="/dm-space/:campaignId/:isOwner/classes"
            element={<DmSpaceClassesView />}
          />
          <Route
            path="/dm-space/:campaignId/:isOwner/spells"
            element={<DmSpaceSpellsView />}
          />
          <Route
            path="/dm-space/:campaignId/:isOwner/subclasses"
            element={<DmSpaceSubclassesView />}
          />
          <Route
            path="/dm-space/:campaignId/:isOwner/species"
            element={<DmSpaceSpeciesView />}
          />
          <Route
            path="/dm-space/:campaignId/:isOwner/feats"
            element={<DmSpaceFeatsView />}
          />
          <Route
            path="/dm-space/:campaignId/:isOwner/backgrounds"
            element={<DmSpaceBackgroundsView />}
          />
        </Route>
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    </HashRouter>
  );
}
