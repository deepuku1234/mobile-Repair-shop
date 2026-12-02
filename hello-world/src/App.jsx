import { useEffect } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { useShopInfo } from './shopInfo.js';
import Home from './pages/Home.jsx';
import Login from './pages/Login.jsx';
import Staff from './pages/Staff.jsx';
import Book from './pages/Book.jsx';
import Cancel from './pages/Cancel.jsx';
import Shop from './pages/Shop.jsx';
import Invoice from './pages/Invoice.jsx';

export default function App() {
  // Browser tab title = the shop's name from the settings (app.shop.name).
  const { name } = useShopInfo();
  useEffect(() => { document.title = name; }, [name]);

  return (
    <Routes>
      {/* Public customer pages */}
      <Route path="/" element={<Home />} />
      <Route path="/book" element={<Book />} />
      <Route path="/cancel" element={<Cancel />} />
      <Route path="/shop" element={<Shop />} />

      {/* Staff (sign-in required; the data behind these pages is protected by the API) */}
      <Route path="/login" element={<Login />} />
      <Route path="/staff" element={<Navigate to="/staff/jobs" replace />} />
      <Route path="/staff/:tab" element={<Staff />} />
      <Route path="/invoice/:id" element={<Invoice />} />

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
