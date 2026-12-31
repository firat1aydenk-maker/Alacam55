using UnityEngine;
using UnityEngine.UI;

namespace Alacam55
{
    public sealed class SignboardUpdater : MonoBehaviour
    {
        [SerializeField] private Text signText;
        [SerializeField] private string businessName = "Alaçam 55";

        public void SetBusinessName(string value)
        {
            businessName = string.IsNullOrWhiteSpace(value) ? "Alaçam 55" : value.Trim();
            if (signText != null)
                signText.text = businessName;
        }

        private void Awake()
        {
            if (signText == null)
                signText = GetComponentInChildren<Text>(true);

            SetBusinessName(businessName);
        }
    }
}
