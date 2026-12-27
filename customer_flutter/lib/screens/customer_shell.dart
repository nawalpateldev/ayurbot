import 'package:flutter/material.dart';

import '../api/ayurbot_api.dart';
import 'catalog_screen.dart';
import 'vaidya_directory_screen.dart';

class CustomerShell extends StatefulWidget {
  const CustomerShell({super.key, required this.api});

  final AyurbotApi api;

  @override
  State<CustomerShell> createState() => _CustomerShellState();
}

class _CustomerShellState extends State<CustomerShell> {
  int _selectedIndex = 0;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: IndexedStack(
        index: _selectedIndex,
        children: [
          CatalogScreen(api: widget.api),
          VaidyaDirectoryScreen(api: widget.api),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _selectedIndex,
        onDestinationSelected: (index) =>
            setState(() => _selectedIndex = index),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.spa_outlined),
            selectedIcon: Icon(Icons.spa),
            label: 'Medicines',
          ),
          NavigationDestination(
            icon: Icon(Icons.medical_services_outlined),
            selectedIcon: Icon(Icons.medical_services),
            label: 'Vaidhyas',
          ),
        ],
      ),
    );
  }
}
