import 'package:flutter/material.dart';

import 'api/ayurbot_api.dart';
import 'screens/customer_shell.dart';
import 'theme/app_theme.dart';

void main() {
  runApp(AyurbotApp(api: AyurbotApi()));
}

class AyurbotApp extends StatelessWidget {
  const AyurbotApp({super.key, required this.api});

  final AyurbotApi api;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Ayurbot',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.light,
      darkTheme: AppTheme.dark,
      themeMode: ThemeMode.system,
      home: CustomerShell(api: api),
    );
  }
}
