# Campus Facilities & Equipment Reservation System
The Campus Facilities & Equipment Reservation System enables students, teaching assistants, faculty, and facility administrators to reserve study rooms, laboratories, meeting spaces, and shared equipment. Different resources have different policies, approval steps, check-in rules, and calendar integrations. The system must avoid conflicting reservations and handle waitlists fairly.
## Modules and Features

**Accounts, Roles & Eligibility**

* **Description**: Campus members have distinct privileges for various resource types.
* **Functionality**: Log in as student/faculty/staff/admin; enforce time limits, training prerequisites, and access permissions.

**Resource Catalog & Hierarchy**

* **Description**: Administrators maintain buildings, rooms, and equipment records.
* **Functionality**: Add/edit locations and assets; show capacity, features, ownership, operating hours, and maintenance periods.

**Search, Availability & Reservations**

* **Description**: Users find appropriate resources and request time slots.
* **Functionality**: Filter by capacity, accessibility, equipment, and schedule; block overlaps; create and modify reservations.

**Approval Rules & Booking Lifecycles**

* **Description**: Some bookings require multiple checks before confirmation.
* **Functionality**: Support immediate and approval-based bookings; route lab requests for safety review; approve/reject/cancel requests.

**Waitlists, Check-In & Notifications**

* **Description**: Reservation changes affect other users waiting for a resource.
* **Functionality**: Join waitlists; notify eligible users when slots reopen; record check-in/no-show and release unused reservations.

**Calendar Sync & Utilization Reports**

* **Description**: Users see bookings on calendars and admins inspect demand.
* **Functionality**: Import/export mock calendar events; display daily schedules; report utilization and frequent cancellations.

## Deliverables

* **System with GUI**: A working, user-friendly desktop, web, or mobile application in any programming language. Core workflows must be demonstrable using real or simulated data.
* **Design Patterns**: At least seven distinct, genuinely integrated GoF patterns spanning the three GoF categories. Merely naming classes after patterns or creating unused examples does not count.
* **UML Class Diagram**: A readable class diagram showing major components, relationships, and the concrete participants in each implemented pattern.
* **Documentation**: Provide a short matrix (pattern, design problem, participating classes, usage scenario, benefit/trade-off), plus a runnable scenarios covering each pattern.
