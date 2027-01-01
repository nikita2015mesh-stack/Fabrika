using Android.App;
using Android.Content.PM;
using Android.OS;
using Microsoft.Xna.Framework;

[assembly: UsesPermission(Android.Manifest.Permission.Internet)]
[assembly: UsesPermission(Android.Manifest.Permission.AccessNetworkState)]
[Activity(Label="Фабрика", MainLauncher=true, Exported=true,
 Theme="@android:style/Theme.NoTitleBar.Fullscreen",
 ScreenOrientation=ScreenOrientation.SensorLandscape,
 ConfigurationChanges=ConfigChanges.Orientation | ConfigChanges.ScreenSize | ConfigChanges.KeyboardHidden)]
public class MainActivity : AndroidGameActivity
{
    FactoryGame game;
    protected override void OnCreate(Bundle state)
    {
        base.OnCreate(state);
        game = new FactoryGame();
        SetContentView((Android.Views.View)game.Services.GetService(typeof(Android.Views.View)));
        game.Run();
    }
}

