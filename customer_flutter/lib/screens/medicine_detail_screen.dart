import 'package:flutter/material.dart';

import '../models/catalog_models.dart';
import '../theme/app_theme.dart';

class MedicineDetailScreen extends StatelessWidget {
  const MedicineDetailScreen({super.key, required this.medicine});

  final Medicine medicine;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Medicine details')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Container(
            height: 190,
            decoration: BoxDecoration(
              color: AppColors.champagneLight,
              borderRadius: BorderRadius.circular(24),
            ),
            child: const Icon(
              Icons.spa_outlined,
              color: AppColors.champagne,
              size: 72,
            ),
          ),
          const SizedBox(height: 22),
          if (medicine.category != null)
            Text(
              medicine.category!.toUpperCase(),
              style: Theme.of(context).textTheme.labelMedium?.copyWith(
                color: AppColors.champagne,
                fontWeight: FontWeight.w800,
                letterSpacing: 1.1,
              ),
            ),
          const SizedBox(height: 6),
          Text(
            medicine.name,
            style: Theme.of(context).textTheme.headlineSmall
                ?.copyWith(fontWeight: FontWeight.w700),
          ),
          if (medicine.brandName != null) ...[
            const SizedBox(height: 4),
            Text(
              medicine.brandName!,
              style: Theme.of(context).textTheme.titleMedium
                  ?.copyWith(color: AppColors.inkSoft),
            ),
          ],
          if (medicine.priceInr != null) ...[
            const SizedBox(height: 16),
            Text(
              '₹${medicine.priceInr!.toStringAsFixed(2)}',
              style: Theme.of(context).textTheme.titleLarge
                  ?.copyWith(fontWeight: FontWeight.w800),
            ),
          ],
          const SizedBox(height: 22),
          if (medicine.description != null)
            _DetailSection(title: 'About', body: medicine.description!),
          if (medicine.ingredients != null)
            _DetailSection(title: 'Ingredients', body: medicine.ingredients!),
          if (medicine.sellerName != null)
            _DetailSection(title: 'Seller', body: medicine.sellerName!),
          if (medicine.dosage != null)
            _DetailSection(title: 'Dosage', body: medicine.dosage!),
          if (medicine.usageInstructions != null)
            _DetailSection(
              title: 'Usage instructions',
              body: medicine.usageInstructions!,
            ),
          const SizedBox(height: 12),
          Text(
            'For product information only. Follow advice from a qualified '
            'health professional.',
            style: Theme.of(context).textTheme.bodySmall
                ?.copyWith(color: AppColors.inkSoft),
          ),
        ],
      ),
    );
  }
}

class _DetailSection extends StatelessWidget {
  const _DetailSection({required this.title, required this.body});

  final String title;
  final String body;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 18),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            title,
            style: Theme.of(context).textTheme.titleSmall
                ?.copyWith(fontWeight: FontWeight.w800),
          ),
          const SizedBox(height: 6),
          Text(body, style: Theme.of(context).textTheme.bodyMedium),
        ],
      ),
    );
  }
}
