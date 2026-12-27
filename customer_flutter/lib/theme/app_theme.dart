import 'package:flutter/material.dart';

abstract final class AppColors {
  static const alabaster = Color(0xFFF7F7F8);
  static const white = Color(0xFFFFFFFF);
  static const hairline = Color(0xFFE2E4E9);
  static const obsidian = Color(0xFF16181D);
  static const champagne = Color(0xFFA97535);
  static const champagneLight = Color(0xFFF3E8D8);
  static const emerald = Color(0xFF0F7B55);
  static const inkSoft = Color(0xFF626873);
}

abstract final class AppTheme {
  static ThemeData get light {
    final scheme =
        ColorScheme.fromSeed(
          seedColor: AppColors.champagne,
          brightness: Brightness.light,
          surface: AppColors.white,
        ).copyWith(
          primary: AppColors.obsidian,
          onPrimary: AppColors.white,
          secondary: AppColors.champagne,
          onSecondary: AppColors.white,
          surface: AppColors.white,
          onSurface: AppColors.obsidian,
          error: const Color(0xFFB3261E),
        );
    return _theme(scheme, AppColors.alabaster);
  }

  static ThemeData get dark {
    final scheme =
        ColorScheme.fromSeed(
          seedColor: AppColors.champagne,
          brightness: Brightness.dark,
        ).copyWith(
          primary: const Color(0xFFF2E5D2),
          secondary: const Color(0xFFD7AA70),
          surface: const Color(0xFF202229),
          onSurface: const Color(0xFFF2F2F3),
        );
    return _theme(scheme, const Color(0xFF111318));
  }

  static ThemeData _theme(ColorScheme scheme, Color scaffoldColor) {
    return ThemeData(
      useMaterial3: true,
      colorScheme: scheme,
      scaffoldBackgroundColor: scaffoldColor,
      appBarTheme: AppBarTheme(
        backgroundColor: scaffoldColor,
        foregroundColor: scheme.onSurface,
        elevation: 0,
        centerTitle: false,
        titleTextStyle: TextStyle(
          color: scheme.onSurface,
          fontSize: 20,
          fontWeight: FontWeight.w700,
        ),
      ),
      cardTheme: CardThemeData(
        color: scheme.surface,
        elevation: 0,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: BorderSide(
            color: scheme.brightness == Brightness.light
                ? AppColors.hairline
                : const Color(0xFF353841),
          ),
        ),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: scheme.surface,
        contentPadding: const EdgeInsets.symmetric(
          horizontal: 16,
          vertical: 15,
        ),
        border: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: BorderSide(color: scheme.outlineVariant),
        ),
        enabledBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: BorderSide(color: scheme.outlineVariant),
        ),
        focusedBorder: OutlineInputBorder(
          borderRadius: BorderRadius.circular(14),
          borderSide: BorderSide(color: scheme.secondary, width: 1.5),
        ),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: scheme.surface,
        indicatorColor: scheme.secondary.withValues(alpha: 0.14),
        labelTextStyle: WidgetStateProperty.resolveWith((states) {
          return TextStyle(
            fontSize: 12,
            fontWeight: states.contains(WidgetState.selected)
                ? FontWeight.w700
                : null,
          );
        }),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          minimumSize: const Size(48, 52),
          shape: RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(14),
          ),
          textStyle: const TextStyle(fontWeight: FontWeight.w700),
        ),
      ),
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(minimumSize: const Size(48, 48)),
      ),
    );
  }
}
