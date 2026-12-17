export type CompanyInfo = {
  id: number;
  name: string;
  role: string;
};

export type LoginResponse = {
  token: string;
  userId: number;
  email: string;
  firstName?: string;
  lastName?: string;
  highestRole?: string;
  companies: CompanyInfo[];
  expiresIn: number;
};

export type DashboardSummary = {
  totalCompanies: number;
  totalRestaurants: number;
  activeRestaurants: number;
  pendingRestaurants: number;
  pendingMenus: number;
  todayLandingViews: number;
  todayMenuOpens: number;
  todayMenuOpenRate?: number;
  topRestaurants: Array<{
    restaurantId: number;
    restaurantName: string;
    views: number;
  }>;
  auditLogs: Array<{
    id: number;
    userEmail?: string;
    action: string;
    status: string;
    description?: string;
    createdAt?: string;
  }>;
};

export function calculateMenuOpenRate(landingViews: number, menuOpens: number): number {
  if (!Number.isFinite(landingViews) || landingViews <= 0) return 0;
  const normalizedOpens = Number.isFinite(menuOpens) ? Math.max(0, menuOpens) : 0;
  return Math.round(Math.min(landingViews, normalizedOpens) * 1000 / landingViews) / 10;
}

export type ApiResponse<T> = {
  success: boolean;
  message: string;
  data: T;
  code?: string;
};

export type PageResponse<T> = {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type Company = {
  id: number;
  name: string;
  slug: string;
  description?: string;
  status: string;
  createdAt?: string;
  updatedAt?: string;
};

export type CreateRestaurantPayload = {
  companyId: number;
  name: string;
  slug: string;
  description?: string;
  address?: string;
  phone?: string;
};

export type AdminUser = {
  id: number;
  email: string;
  fullName?: string;
  globalRole?: string;
  isActive: boolean;
  emailVerified: boolean;
  companies: CompanyInfo[];
  createdAt?: string;
};

export type Restaurant = {
  id: number;
  companyId: number;
  name: string;
  slug: string;
  description?: string;
  address?: string;
  phone?: string;
  status: string;
  monthlyUploadQuota: number;
  monthlyUploadsUsed: number;
  createdAt?: string;
};

export type MenuApproval = {
  id: number;
  restaurantId: number;
  language: string;
  fileSizeBytes?: number;
  status: string;
  versionNumber: number;
  createdAt?: string;
};

export type RestaurantApproval = {
  requestId: number;
  restaurantId: number;
  restaurant: Restaurant;
};

export type SlugChange = {
  id: number;
  restaurantId: number;
  currentSlug: string;
  requestedSlug: string;
  status: string;
  createdAt?: string;
};

export type RestaurantPermission =
  | 'VIEW_RESTAURANT'
  | 'VIEW_MENU'
  | 'UPLOAD_MENU'
  | 'VIEW_QR_CODE';

export type RestaurantUserAssignment = {
  id: number;
  companyId: number;
  restaurantId: number;
  restaurantName: string;
  restaurantSlug: string;
  userId: number;
  userEmail: string;
  userFirstName?: string;
  userLastName?: string;
  permissions: RestaurantPermission[];
  active: boolean;
  createdAt?: string;
  updatedAt?: string;
};

export type AuditLog = {
  id: number;
  userId?: number;
  userEmail?: string;
  action: string;
  description?: string;
  entityType?: string;
  entityId?: number;
  details?: string;
  status: string;
  errorMessage?: string;
  ipAddress?: string;
  userAgent?: string;
  createdAt?: string;
};

export type QrCode = {
  format: string;
  content: string;
  data: string;
};

export type PublicRestaurant = {
  id: number;
  name: string;
  slug: string;
  address?: string;
  phone?: string;
  logoUrl?: string;
  openUrl?: string;
  openUrls?: Record<string, string>;
  languages: string[];
  redirectUrl?: string;
  status: string;
};
