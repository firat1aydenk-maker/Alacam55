using System;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.Universal;

namespace Alacam55.Editor
{
    [InitializeOnLoad]
    internal static class UnityProjectSetup
    {
        private const string RendererAssetPath = "Assets/Settings/AlacamMobileRenderer.asset";
        private const string PipelineAssetPath = "Assets/Settings/AlacamMobileURP.asset";

        static UnityProjectSetup()
        {
            EditorApplication.delayCall += EnsureMobileUrpAsset;
        }

        internal static void EnsureMobileUrpAsset()
        {
            if (EditorApplication.isCompiling || EditorApplication.isUpdating)
                return;

            var pipeline = AssetDatabase.LoadAssetAtPath<UniversalRenderPipelineAsset>(PipelineAssetPath);
            if (pipeline == null)
            {
                if (!AssetDatabase.IsValidFolder("Assets/Settings"))
                    AssetDatabase.CreateFolder("Assets", "Settings");

                var renderer = AssetDatabase.LoadAssetAtPath<UniversalRendererData>(RendererAssetPath);
                if (renderer == null)
                {
                    renderer = ScriptableObject.CreateInstance<UniversalRendererData>();
                    AssetDatabase.CreateAsset(renderer, RendererAssetPath);
                }

                pipeline = UniversalRenderPipelineAsset.Create(renderer);
                AssetDatabase.CreateAsset(pipeline, PipelineAssetPath);
            }

            GraphicsSettings.defaultRenderPipeline = pipeline;
            QualitySettings.renderPipeline = pipeline;
            AssetDatabase.SaveAssets();
        }
    }

    internal sealed class AndroidBuildConfiguration : IPreprocessBuildWithReport
    {
        public int callbackOrder => -1000;

        public void OnPreprocessBuild(BuildReport report)
        {
            if (report.summary.platform != BuildTarget.Android)
                return;

            UnityProjectSetup.EnsureMobileUrpAsset();
            PlayerSettings.SetApplicationIdentifier(BuildTargetGroup.Android, "com.aistudio.alacam55.kxmpzq");
            PlayerSettings.Android.minSdkVersion = AndroidSdkVersions.AndroidApiLevel24;
            PlayerSettings.Android.targetSdkVersion = (AndroidSdkVersions)35;
            PlayerSettings.SetScriptingBackend(BuildTargetGroup.Android, ScriptingImplementation.IL2CPP);
            PlayerSettings.Android.targetArchitectures = AndroidArchitecture.ARM64;
            PlayerSettings.Android.textureCompressionFormats = new[] { TextureCompressionFormat.ASTC };

            string requestedVersionCode = Environment.GetEnvironmentVariable("UNITY_ANDROID_VERSION_CODE");
            if (!string.IsNullOrEmpty(requestedVersionCode))
            {
                if (!int.TryParse(requestedVersionCode, out int versionCode) || versionCode < 1)
                    throw new BuildFailedException("UNITY_ANDROID_VERSION_CODE must be a positive integer.");

                PlayerSettings.Android.bundleVersionCode = versionCode;
            }
        }
    }

    internal sealed class AndroidAstcTextureDefaults : AssetPostprocessor
    {
        private void OnPreprocessTexture()
        {
            var androidSettings = new TextureImporterPlatformSettings
            {
                name = "Android",
                overridden = true,
                format = TextureImporterFormat.ASTC_6x6,
                maxTextureSize = 2048
            };
            ((TextureImporter)assetImporter).SetPlatformTextureSettings(androidSettings);
        }
    }
}
