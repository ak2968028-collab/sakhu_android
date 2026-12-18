import 'package:material_ui/material_ui.dart';

class AppColors {
  static const bg = Color(0xFFFAF6F0);
  static const surface = Colors.white;
  static const warm = Color(0xFFF3EADC);
  static const warmCard = Color(0xFFFCFAF7);
  static const tabBar = Color(0xFFEFE4D4);
  static const chip = Color(0xFFF0E2CF);
  static const ink = Color(0xFF241911);
  static const muted = Color(0xFF655344);
  static const woodDark = Color(0xFF4A2C18);
  static const woodMid = Color(0xFF7C4A26);
  static const woodLight = Color(0xFFB97A45);
  static const accent = Color(0xFFA64B1E);
  static const accentDark = Color(0xFF883B15);
  static const border = Color(0xFFE3D5C3);
  static const inputBorder = Color(0xFFD7C5AE);
  static const gold = Color(0xFFE4C4A2);
  static const peach = Color(0xFFFFD7A8);
  static const softOrange = Color(0xFFFFF7ED);
  static const softOrangeBorder = Color(0xFFD7B590);
  static const whatsapp = Color(0xFF256D3B);
  static const danger = Color(0xFFB91C1C);
}

ThemeData buildTheme() {
  final scheme = ColorScheme.fromSeed(
    seedColor: AppColors.woodDark,
    primary: AppColors.woodDark,
    secondary: AppColors.accent,
    surface: AppColors.bg,
  );
  OutlineInputBorder border(Color c, [double w = 1]) => OutlineInputBorder(
        borderRadius: BorderRadius.circular(10),
        borderSide: BorderSide(color: c, width: w),
      );

  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: AppColors.bg,
    appBarTheme: const AppBarTheme(
      backgroundColor: AppColors.bg,
      foregroundColor: AppColors.ink,
      elevation: 0,
      scrolledUnderElevation: 0,
      surfaceTintColor: Colors.transparent,
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: Colors.white,
      isDense: true,
      contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 12),
      border: border(AppColors.inputBorder),
      enabledBorder: border(AppColors.inputBorder),
      focusedBorder: border(AppColors.accent, 2),
      labelStyle: const TextStyle(color: AppColors.muted, fontWeight: FontWeight.w600),
      floatingLabelStyle: const TextStyle(color: AppColors.accent, fontWeight: FontWeight.w700),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: Colors.white,
      indicatorColor: AppColors.warm,
      height: 64,
      labelTextStyle: WidgetStateProperty.resolveWith(
        (s) => TextStyle(
          fontSize: 11,
          fontWeight: FontWeight.w700,
          color: s.contains(WidgetState.selected) ? AppColors.accent : AppColors.woodDark,
        ),
      ),
      iconTheme: WidgetStateProperty.resolveWith(
        (s) => IconThemeData(
          size: 22,
          color: s.contains(WidgetState.selected) ? AppColors.accent : AppColors.muted,
        ),
      ),
    ),
    snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating),
  );
}
