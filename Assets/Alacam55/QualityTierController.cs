using UnityEngine;

namespace Alacam55
{
    public sealed class QualityTierController : MonoBehaviour
    {
        [SerializeField] private int mobileQualityLevel;
        [SerializeField, Range(30, 120)] private int targetFrameRate = 60;

        private void Awake()
        {
            if (QualitySettings.names.Length > 0)
                QualitySettings.SetQualityLevel(Mathf.Clamp(mobileQualityLevel, 0, QualitySettings.names.Length - 1), true);

            Application.targetFrameRate = targetFrameRate;
            QualitySettings.vSyncCount = 0;
        }
    }
}
