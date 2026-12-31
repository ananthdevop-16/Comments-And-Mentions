import { lazy } from "react";
import {
  Navigate,
  Route,
  Routes,
} from "react-router-dom";

import PublicRoute from "./PublicRoute";
import ProtectedRoute from "./ProtectedRoute";
import AdminRoute from "./AdminRoute";

import AppLayout from "../components/layout/AppLayout";

const EmailTemplatesPage = lazy(() => import("../features/templates/pages/EmailTemplatesPage"));
const LoginPage = lazy(() => import("../features/auth/pages/LoginPage"));
const ProfilePage = lazy(() => import("../features/auth/pages/ProfilePage"));
const NotificationHistoryPage = lazy(() => import("../features/notifications/pages/NotificationHistoryPage"));
const ForbiddenPage = lazy(() => import("../pages/ForbiddenPage"));
const NotFoundPage = lazy(() => import("../pages/NotFoundPage"));
const TasksPage = lazy(() => import("../features/items/pages/TasksPage"));
const DiscussionPage = lazy(() => import("../features/items/pages/DiscussionPage"));
const LinkedCommentPage = lazy(() => import("../features/comments/pages/LinkedCommentPage"));

export default function AppRoutes() {

  return (
    <Routes>

      <Route
        path="/"
        element={<Navigate to="/tasks" replace />}
      />

      <Route element={<PublicRoute />}>

        <Route
          path="/login"
          element={<LoginPage />}
        />

      </Route>

      <Route element={<ProtectedRoute />}>

        
        <Route element={<AppLayout />}>

          <Route
            path="/tasks"
            element={<TasksPage />}
          />
          <Route
            path="/items/:itemType/:itemId"
            element={<DiscussionPage />}
          />
          <Route
            path="/tasks/:itemType/:itemId"
            element={<DiscussionPage />}
          />
          <Route
            path="/profile"
            element={<ProfilePage />}
          />
          <Route
            path="/comments/:commentId"
            element={<LinkedCommentPage />}
          />
          <Route element={<AdminRoute />}>

            <Route
              path="/admin/notifications"
              element={<NotificationHistoryPage />}
            />

            <Route
              path="/admin/templates"
              element={<EmailTemplatesPage />}
            />

          </Route>

        </Route>

      </Route>

      <Route
        path="/403"
        element={<ForbiddenPage />}
      />

      <Route
        path="*"
        element={<NotFoundPage />}
      />

    </Routes>
  );
} 
