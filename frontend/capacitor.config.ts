import { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.fokusflow.app',
  appName: 'FokusFlow',
  webDir: 'dist/fokusflow-frontend',
  server: {
    androidScheme: 'https',
    reloadUrl: 'http://localhost:4200'  // Für Entwicklung mit Live Reload
  },
  plugins: {
    PushNotifications: {
      presentationOptions: ["badge", "sound", "alert"]
    },
    LocalNotifications: {
      smallIcon: "ic_stat_icon_config_sample"
    }
  }
};

export default config;
