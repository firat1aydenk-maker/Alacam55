using UnityEngine;
using EnhancedTouch = UnityEngine.InputSystem.EnhancedTouch;

namespace Alacam55
{
    [RequireComponent(typeof(Rigidbody))]
    public sealed class VehicleController : MonoBehaviour
    {
        [SerializeField, Min(0f)] private float acceleration = 12f;
        [SerializeField, Min(0f)] private float turnSpeed = 100f;
        [SerializeField, Min(0f)] private float maxSpeed = 18f;
        private Rigidbody body;

        private void Awake()
        {
            body = GetComponent<Rigidbody>();
        }

        private void OnEnable()
        {
            EnhancedTouch.EnhancedTouchSupport.Enable();
        }

        private void OnDisable()
        {
            EnhancedTouch.EnhancedTouchSupport.Disable();
        }

        private void FixedUpdate()
        {
            float steering = ReadSteering();
            Vector3 velocity = body.velocity;
            if (velocity.sqrMagnitude < maxSpeed * maxSpeed)
                body.AddForce(transform.forward * acceleration, ForceMode.Acceleration);

            body.MoveRotation(body.rotation * Quaternion.Euler(0f, steering * turnSpeed * Time.fixedDeltaTime, 0f));
        }

        private static float ReadSteering()
        {
            if (EnhancedTouch.Touch.activeTouches.Count == 0)
                return 0f;

            float center = Screen.width * 0.5f;
            return Mathf.Clamp((EnhancedTouch.Touch.activeTouches[0].screenPosition.x - center) / Mathf.Max(center, 1f), -1f, 1f);
        }
    }
}
