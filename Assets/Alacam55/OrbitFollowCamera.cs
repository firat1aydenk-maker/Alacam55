using UnityEngine;
using EnhancedTouch = UnityEngine.InputSystem.EnhancedTouch;

namespace Alacam55
{
    public sealed class OrbitFollowCamera : MonoBehaviour
    {
        [SerializeField] private Transform target;
        [SerializeField, Min(0.1f)] private float distance = 7f;
        [SerializeField, Range(0f, 80f)] private float pitch = 20f;
        [SerializeField, Min(0f)] private float sensitivity = 0.12f;
        [SerializeField, Min(0f)] private float positionLerp = 8f;
        private float yaw;

        private void OnEnable()
        {
            EnhancedTouch.EnhancedTouchSupport.Enable();
        }

        private void OnDisable()
        {
            EnhancedTouch.EnhancedTouchSupport.Disable();
        }

        private void LateUpdate()
        {
            if (target == null)
                return;

            if (EnhancedTouch.Touch.activeTouches.Count > 0)
            {
                Vector2 delta = EnhancedTouch.Touch.activeTouches[0].delta;
                yaw += delta.x * sensitivity;
                pitch = Mathf.Clamp(pitch - delta.y * sensitivity, 5f, 70f);
            }

            Quaternion orbit = Quaternion.Euler(pitch, yaw, 0f);
            Vector3 desiredPosition = target.position - orbit * Vector3.forward * distance;
            transform.position = Vector3.Lerp(transform.position, desiredPosition, positionLerp * Time.deltaTime);
            transform.rotation = Quaternion.LookRotation(target.position - transform.position, Vector3.up);
        }
    }
}
