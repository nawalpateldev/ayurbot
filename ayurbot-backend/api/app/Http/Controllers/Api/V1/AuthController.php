<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;

class AuthController extends Controller
{
    public function login(Request $request): JsonResponse
    {
        $credentials = $request->validate([
            'email' => ['required', 'email', 'max:160'],
            'password' => ['required', 'string', 'max:200'],
            'device_name' => ['nullable', 'string', 'max:80'],
        ]);

        $email = strtolower(trim($credentials['email']));
        $user = User::whereRaw('LOWER(email) = ?', [$email])->first();

        if (! $user || ! Hash::check($credentials['password'], $user->password)) {
            return response()->json([
                'error' => ['code' => 'INVALID_CREDENTIALS'],
                'message' => 'Invalid email or password.',
            ], 401);
        }

        $allowedPortalRoles = ['seller', 'admin', 'finance_admin', 'super_admin'];
        if (! in_array($user->role, $allowedPortalRoles, true)) {
            return response()->json([
                'error' => ['code' => 'ROLE_NOT_ALLOWED'],
                'message' => 'This portal is restricted to verified sellers and platform administrators.',
            ], 403);
        }

        $deviceName = trim((string) ($credentials['device_name'] ?? 'ayurbot-web-portal'));
        $token = $user->createToken($deviceName !== '' ? $deviceName : 'ayurbot-web-portal')->plainTextToken;

        return response()->json([
            'token' => $token,
            'user' => [
                'id' => $user->id,
                'name' => $user->name,
                'email' => $user->email,
                'role' => $user->role,
            ],
        ]);
    }

    public function me(Request $request): JsonResponse
    {
        $user = $request->user();

        return response()->json([
            'user' => [
                'id' => $user->id,
                'name' => $user->name,
                'email' => $user->email,
                'role' => $user->role,
            ],
        ]);
    }

    public function logout(Request $request): JsonResponse
    {
        $request->user()?->currentAccessToken()?->delete();

        return response()->json(['logged_out' => true]);
    }
}
