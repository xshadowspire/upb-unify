import { BrowserRouter, Navigate, Route, Routes, useParams } from "react-router-dom";
import Layout from "./components/Layout";
import { AuthProvider } from "./context/AuthContext";
import Admin from "./pages/Admin";
import Communities from "./pages/Communities";
import Community from "./pages/Community";
import CreateCommunity from "./pages/CreateCommunity";
import CreatePost from "./pages/CreatePost";
import Home from "./pages/Home";
import Login from "./pages/Login";
import Materials from "./pages/Materials";
import Mod from "./pages/Mod";
import NotFound from "./pages/NotFound";
import PostDetail from "./pages/PostDetail";
import Notifications from "./pages/Notifications";
import Profile from "./pages/Profile";
import Register from "./pages/Register";
import Verify from "./pages/Verify";

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route path="/" element={<Home />} />
            <Route path="/login" element={<Login />} />
            <Route path="/register" element={<Register />} />
            <Route path="/verify" element={<Verify />} />
            <Route path="/communities" element={<Communities />} />
            <Route path="/communities/new" element={<CreateCommunity />} />
            <Route path="/c/:name" element={<Community />} />
            <Route path="/submit" element={<CreatePost />} />
            <Route path="/post/:id" element={<PostDetail />} />
            <Route path="/materials/:slug" element={<Materials />} />
            <Route path="/profile" element={<Profile />} />
            <Route path="/notifications" element={<Notifications />} />
            <Route path="/admin" element={<Admin />} />
            <Route path="/admin/users" element={<Admin tab="users" />} />
            <Route path="/admin/audit" element={<Admin tab="audit" />} />
            <Route path="/mod" element={<Mod />} />
            <Route path="/mod/:faculty" element={<Mod />} />
            <Route path="/mod/:faculty/log" element={<Mod log />} />
            <Route path="/r/:name" element={<CommunityRedirect />} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

function CommunityRedirect() {
  const { name } = useParams();
  return <Navigate to={`/c/${name}`} replace />;
}
