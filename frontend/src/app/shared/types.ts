export interface Plan { id: string; title: string; weekStart: string; }
export interface FocusBlock { id: string; goal: string; startAt: string; endAt: string; status: string; checkupAt?: string; }
export interface Reflection { id: string; focusBlockId?: string; goalId?: string; score?: number; note?: string; createdAt: string; workspaceId?: string; }
export interface Preferences {
	userId: string;
	// user profile
	name?: string;
	email?: string;
	timezone?: string;
	// notification settings
	notifyEmail?: string;
	notifications?: {
		email?: boolean;
		push?: boolean;
		sms?: boolean;
	};
	pushToken?: string;
	quietHours?: string;
}
export interface DailyMetrics { day: string; userId: string; focusMinutes: number; blocksDone: number; avgScore?: number; }

// Helper function to format dates in German format (DD.MM.YYYY)
export function formatDateGerman(dateString?: string | null): string {
	if (!dateString) return '';
	try {
		// If already in DD.MM.YYYY format, return as is
		if (dateString.includes('.')) return dateString;
		
		// Handle YYYY-MM-DD format
		const parts = dateString.split('-');
		if (parts.length === 3 && parts[0].length === 4) {
			return `${parts[2]}.${parts[1]}.${parts[0]}`;
		}
		
		// Handle ISO date strings
		const date = new Date(dateString);
		if (!isNaN(date.getTime())) {
			const day = String(date.getDate()).padStart(2, '0');
			const month = String(date.getMonth() + 1).padStart(2, '0');
			const year = date.getFullYear();
			return `${day}.${month}.${year}`;
		}
		
		return dateString;
	} catch (e) {
		return dateString || '';
	}
}

// Helper function to format date-time in German format (DD.MM.YYYY HH:mm)
export function formatDateTimeGerman(dateString?: string | null): string {
	if (!dateString) return '';
	try {
		const date = new Date(dateString);
		if (!isNaN(date.getTime())) {
			const day = String(date.getDate()).padStart(2, '0');
			const month = String(date.getMonth() + 1).padStart(2, '0');
			const year = date.getFullYear();
			const hours = String(date.getHours()).padStart(2, '0');
			const minutes = String(date.getMinutes()).padStart(2, '0');
			return `${day}.${month}.${year} ${hours}:${minutes}`;
		}
		return dateString;
	} catch (e) {
		return dateString || '';
	}
}
