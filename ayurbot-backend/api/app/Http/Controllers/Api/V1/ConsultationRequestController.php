<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;

class ConsultationRequestController extends Controller
{
    public function store(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'vaidhya_id' => [
                'required',
                'integer',
                Rule::exists('sellers', 'id')->where(fn ($query) => $query
                    ->where('seller_type', 'vaidhya')
                    ->where('is_demo', false)
                    ->where('approval_status', 'approved')
                    ->whereExists(fn ($credentials) => $credentials
                        ->selectRaw('1')
                        ->from('practitioner_credentials')
                        ->whereColumn('practitioner_credentials.seller_id', 'sellers.id')
                        ->where('practitioner_credentials.status', 'approved')
                        ->whereNotNull('practitioner_credentials.reviewed_at')
                        ->whereNotNull('practitioner_credentials.reviewed_by_user_id'))),
            ],
            'full_name' => ['required', 'string', 'min:2', 'max:120'],
            'phone' => ['required', 'string', 'max:24', 'regex:/^\+?[0-9][0-9 ()-]{7,19}$/'],
            'preferred_language' => ['required', 'string', 'min:2', 'max:40'],
            'preferred_time' => ['required', 'date', 'after:now'],
            'consent' => ['required', 'accepted'],
            'symptoms' => ['prohibited'],
            'history' => ['prohibited'],
            'medical_history' => ['prohibited'],
        ]);

        $id = DB::table('consultation_requests')->insertGetId([
            'vaidhya_id' => $validated['vaidhya_id'],
            'full_name' => $validated['full_name'],
            'phone' => $validated['phone'],
            'preferred_language' => $validated['preferred_language'],
            'preferred_time' => date('Y-m-d H:i:s', strtotime($validated['preferred_time'])),
            'consent' => true,
            'consented_at' => now(),
            'status' => 'pending',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return response()->json(['id' => $id, 'status' => 'pending'], 201);
    }
}
