import 'package:flutter/material.dart';

import '../api/ayurbot_api.dart';
import '../models/catalog_models.dart';
import '../theme/app_theme.dart';
import 'medicine_detail_screen.dart';
import 'screen_components.dart';

class CatalogScreen extends StatefulWidget {
  const CatalogScreen({super.key, required this.api});

  final AyurbotApi api;

  @override
  State<CatalogScreen> createState() => _CatalogScreenState();
}

class _CatalogScreenState extends State<CatalogScreen> {
  final _queryController = TextEditingController();
  final _regionController = TextEditingController(text: 'Kerala');
  List<Medicine> _medicines = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _queryController.dispose();
    _regionController.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final medicines = await widget.api.getMedicines(
        query: _queryController.text.trim(),
        region: _regionController.text.trim(),
      );
      if (!mounted) return;
      setState(() {
        _medicines = medicines;
        _loading = false;
      });
    } on ApiException catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error.message;
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            ScreenHeader(
              eyebrow: 'Rooted in your region',
              title: 'Find your\nAyurveda.',
              subtitle: 'Explore medicines shared by approved practitioners near you.',
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              child: Column(
                children: [
                  TextField(
                    controller: _queryController,
                    textInputAction: TextInputAction.search,
                    onSubmitted: (_) => _load(),
                    decoration: InputDecoration(
                      hintText: 'Search medicines, ingredients…',
                      prefixIcon: const Icon(Icons.search),
                      suffixIcon: IconButton(
                        tooltip: 'Search catalog',
                        onPressed: _load,
                        icon: const Icon(Icons.arrow_forward_rounded),
                      ),
                    ),
                  ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: _regionController,
                    textInputAction: TextInputAction.search,
                    onSubmitted: (_) => _load(),
                    decoration: const InputDecoration(
                      hintText: 'Region',
                      prefixIcon: Icon(Icons.location_on_outlined),
                      isDense: true,
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 20),
            Expanded(
              child: _loading
                  ? const Center(child: CircularProgressIndicator())
                  : _error != null
                  ? LoadError(message: _error!, onRetry: _load)
                  : _medicines.isEmpty
                  ? _EmptyCatalog(onRefresh: _load)
                  : RefreshIndicator(
                      onRefresh: _load,
                      child: ListView(
                        padding: const EdgeInsets.fromLTRB(20, 0, 20, 18),
                        children: [
                          Row(
                            children: [
                              Text(
                                'Regional picks',
                                style: Theme.of(context).textTheme.titleLarge
                                    ?.copyWith(fontWeight: FontWeight.w700),
                              ),
                              const Spacer(),
                              Text(
                                '${_medicines.length} found',
                                style: Theme.of(context).textTheme.labelMedium
                                    ?.copyWith(color: AppColors.inkSoft),
                              ),
                            ],
                          ),
                          const SizedBox(height: 14),
                          for (final medicine in _medicines) ...[
                            _MedicineCard(
                              medicine: medicine,
                              onTap: () => Navigator.of(context).push(
                                MaterialPageRoute<void>(
                                  builder: (_) =>
                                      MedicineDetailScreen(medicine: medicine),
                                ),
                              ),
                            ),
                            const SizedBox(height: 12),
                          ],
                        ],
                      ),
                    ),
            ),
          ],
        ),
      ),
    );
  }
}

class _EmptyCatalog extends StatelessWidget {
  const _EmptyCatalog({required this.onRefresh});

  final VoidCallback onRefresh;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(28),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.eco_outlined, size: 44),
            const SizedBox(height: 12),
            Text(
              'No medicines found',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 6),
            const Text('Try another search or region.'),
            TextButton.icon(
              onPressed: onRefresh,
              icon: const Icon(Icons.refresh),
              label: const Text('Refresh'),
            ),
          ],
        ),
      ),
    );
  }
}

class _MedicineCard extends StatelessWidget {
  const _MedicineCard({required this.medicine, required this.onTap});

  final Medicine medicine;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(20),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Row(
            children: [
              Container(
                width: 76,
                height: 82,
                decoration: BoxDecoration(
                  color: AppColors.champagneLight,
                  borderRadius: BorderRadius.circular(15),
                ),
                child: const Icon(
                  Icons.spa_outlined,
                  color: AppColors.champagne,
                  size: 33,
                ),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    if (medicine.category != null)
                      Text(
                        medicine.category!.toUpperCase(),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.labelSmall?.copyWith(
                          color: AppColors.champagne,
                          fontWeight: FontWeight.w800,
                          letterSpacing: 0.8,
                        ),
                      ),
                    const SizedBox(height: 4),
                    Text(
                      medicine.name,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: Theme.of(context).textTheme.titleMedium
                          ?.copyWith(fontWeight: FontWeight.w700),
                    ),
                    if (medicine.brandName != null) ...[
                      const SizedBox(height: 3),
                      Text(
                        medicine.brandName!,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.bodySmall
                            ?.copyWith(color: AppColors.inkSoft),
                      ),
                    ],
                    const SizedBox(height: 8),
                    Row(
                      children: [
                        if (medicine.region != null) ...[
                          const Icon(
                            Icons.location_on_outlined,
                            size: 14,
                            color: AppColors.inkSoft,
                          ),
                          const SizedBox(width: 2),
                          Expanded(
                            child: Text(
                              medicine.region!,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: Theme.of(context).textTheme.labelSmall
                                  ?.copyWith(color: AppColors.inkSoft),
                            ),
                          ),
                        ] else
                          const Spacer(),
                        if (medicine.priceInr != null)
                          Text(
                            '₹${medicine.priceInr!.toStringAsFixed(0)}',
                            style: Theme.of(context).textTheme.titleSmall
                                ?.copyWith(fontWeight: FontWeight.w800),
                          ),
                      ],
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 5),
              const Icon(Icons.chevron_right, color: AppColors.inkSoft),
            ],
          ),
        ),
      ),
    );
  }
}
