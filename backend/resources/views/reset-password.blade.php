<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reset password</title>
</head>
<body style="font-family: sans-serif; max-width: 360px; margin: 48px auto; padding: 0 16px">
    <h1>Reset password</h1>

    @if (session('done'))
        <p>{{ session('done') }}</p>
    @else
        @foreach ($errors->all() as $error)
            <p style="color: #b00020">{{ $error }}</p>
        @endforeach

        <form method="POST" action="{{ route('password.update') }}">
            @csrf
            <input type="hidden" name="token" value="{{ $token }}">
            <p><label>Email<br><input type="email" name="email" value="{{ old('email', $email) }}" required></label></p>
            <p><label>New password<br><input type="password" name="password" minlength="8" required></label></p>
            <p><label>Repeat password<br><input type="password" name="password_confirmation" minlength="8" required></label></p>
            <button type="submit">Change password</button>
        </form>
    @endif
</body>
</html>
